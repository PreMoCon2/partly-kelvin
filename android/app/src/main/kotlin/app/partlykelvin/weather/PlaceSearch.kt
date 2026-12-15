package app.partlykelvin.weather

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputFilter
import android.text.InputFilter.LengthFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.concurrent.ExecutorService
import java.util.concurrent.Future
import java.util.function.Consumer

@SuppressLint("ViewConstructor") // Constructed in code with its screen dependencies.
internal class PlaceSearch(
    private val ui: Ui?,
    private val store: WeatherStore?,
    private val client: WeatherClient,
    private val worker: ExecutorService,
    private val choose: Consumer<Place?>,
    back: Runnable,
    nearby: Runnable
) : LinearLayout(ui!!.context) {
    private val main = Handler(Looper.getMainLooper())
    private val input: EditText
    private val results: LinearLayout?
    private var pending: Runnable? = null
    private var active: Future<*>? = null
    private var version = 0
    private var closed = false

    init {
        orientation = VERTICAL
        setPadding(ui!!.dp(16f), ui.dp(10f), ui.dp(16f), ui.dp(8f))

        val header = ui.row()
        header.addView(ui.button("Back", Ui.BLUE, Ui.ICE, back))
        header.addView(ui.title("Places", 23f), ui.weight())
        addView(header, ui.block(0))

        input = EditText(ui.context)
        input.isSingleLine = true
        input.textSize = 16f
        input.setTextColor(Ui.INK)
        input.setHintTextColor(Ui.MUTED)
        input.hint = "City or postal code"
        input.imeOptions = EditorInfo.IME_ACTION_SEARCH
        input.inputType = (InputType.TYPE_CLASS_TEXT
                or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        input.filters = arrayOf<InputFilter>(LengthFilter(85))
        input.minHeight = ui.dp(53f)
        input.setPadding(ui.dp(16f), ui.dp(8f), ui.dp(16f), ui.dp(8f))
        input.background = ui.shape(Ui.WHITE, 18f, Ui.LINE)
        addView(input, ui.block(8))

        val scroll = ScrollView(ui.context)
        scroll.isVerticalScrollBarEnabled = false
        results = ui.column()
        results.setPadding(0, 0, 0, ui.dp(14f))
        scroll.addView(results, FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP))
        val scrollParams = LayoutParams(Ui.MATCH, 0, 1f)
        scrollParams.topMargin = ui.dp(10f)
        addView(scroll, scrollParams)
        showSaved(nearby)

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                text: CharSequence,
                start: Int,
                count: Int,
                after: Int
            ) {
            }

            override fun afterTextChanged(text: Editable) {}
            override fun onTextChanged(text: CharSequence, start: Int, before: Int, count: Int) {
                queue(text.toString().trim { it <= ' ' }, false, nearby)
            }
        })
        input.setOnEditorActionListener { view: TextView?, action: Int, event: KeyEvent? ->
            if (action == EditorInfo.IME_ACTION_SEARCH) {
                queue(input.text.toString().trim { it <= ' ' }, true, nearby)
                hideKeyboard()
                return@setOnEditorActionListener true
            }
            false
        }
        input.requestFocus()
        main.postDelayed({
            val keyboard = keyboard()
            if (!closed && keyboard != null) {
                keyboard.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
            }
        }, 120)
    }

    private fun queue(query: String, immediate: Boolean, nearby: Runnable) {
        cancelRequest()
        if (query.isEmpty()) {
            showSaved(nearby)
            return
        }
        results!!.removeAllViews()
        if (query.length < 2) {
            results.addView(
                ui!!.text(
                    "Enter at least two characters.",
                    14f,
                    Ui.MUTED,
                    false
                ), ui.block(8)
            )
            return
        }
        results.addView(ui!!.text("Searching places…", 14f, Ui.MUTED, false), ui.block(8))
        val request = version
        pending = Runnable {
            active = worker.submit {
                try {
                    val places = client.search(query)
                    main.post { showResults(request, query, places) }
                } catch (exception: Exception) {
                    main.post {
                        if (!closed && request == version) {
                            results.removeAllViews()
                            results.addView(
                                ui.text(
                                    "Search is unavailable. Check your connection.",
                                    14f, Ui.MUTED, false
                                ), ui.block(8)
                            )
                            results.addView(ui.button(
                                "Try again", Ui.BLUE, Ui.WHITE
                            ) { queue(query, true, nearby) }, ui.block(8)
                            )
                        }
                    }
                }
            }
        }
        main.postDelayed(pending!!, (if (immediate) 0 else 400).toLong())
    }

    private fun showResults(request: Int, query: String, places: List<Place?>?) {
        if (closed || request != version) {
            return
        }
        results!!.removeAllViews()
        if (places!!.isEmpty()) {
            results.addView(
                ui!!.text(
                    "No places found for “$query”.",
                    14f, Ui.MUTED, false
                ), ui.block(8)
            )
        } else {
            for (place in places) {
                addPlace(place)
            }
        }
    }

    private fun showSaved(nearby: Runnable) {
        results!!.removeAllViews()
        results.addView(
            ui!!.button(
                "Use my location",
                Ui.BLUE,
                Ui.WHITE,
                nearby
            ), ui.block(0)
        )

        val favorites = store!!.favorites()
        val listed: MutableSet<String> = HashSet()
        if (!favorites!!.isEmpty()) {
            results.addView(ui.title("Saved places", 17f), ui.block(17))
            for (place in favorites) {
                listed.add(place!!.id)
                addPlace(place)
            }
        }
        val recents = store.recents()
        recents!!.removeIf { place: Place? ->
            listed.contains(
                place!!.id
            )
        }
        if (!recents.isEmpty()) {
            results.addView(ui.title("Recent searches", 17f), ui.block(17))
            for (place in recents) {
                addPlace(place)
            }
        }
    }

    private fun addPlace(place: Place?) {
        val label = if (place!!.subtitle.trim { it <= ' ' }.isEmpty()
        ) place.name else """
     ${place.name}
     ${place.subtitle}
     """.trimIndent()
        val result =
            ui!!.button(label, Ui.INK, Ui.WHITE) { choose.accept(place) }
        result.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        result.minHeight = ui.dp(56f)
        results!!.addView(result, ui.block(6))
    }

    fun close() {
        closed = true
        hideKeyboard()
        cancelRequest()
        main.removeCallbacksAndMessages(null)
    }

    private fun cancelRequest() {
        version++
        if (pending != null) {
            main.removeCallbacks(pending!!)
        }
        if (active != null) {
            active!!.cancel(true)
        }
    }

    private fun hideKeyboard() {
        val keyboard = keyboard()
        if (keyboard != null) {
            keyboard.hideSoftInputFromWindow(input.windowToken, 0)
        }
    }

    private fun keyboard(): InputMethodManager? {
        return context.getSystemService<InputMethodManager>(InputMethodManager::class.java)
    }
}
