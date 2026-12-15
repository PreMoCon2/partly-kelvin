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
import java.util.function.Predicate

@SuppressLint("ViewConstructor") // Constructed in code with its screen dependencies.
internal class PlaceSearch(
    private val ui: Ui?,
    private val store: WeatherStore?,
    private val client: WeatherClient,
    private val worker: ExecutorService,
    private val choose: Consumer<Place?>,
    back: Runnable,
    nearby: Runnable,
    private val showRecent: Boolean
) : LinearLayout(ui!!.context) {
    private val main: Handler = Handler(Looper.getMainLooper())
    private val input: EditText
    private val results: LinearLayout?
    private var pending: Runnable? = null
    private var active: Future<*>? = null
    private var version: Int = 0
    private var closed: Boolean = false

    init {
        setOrientation(VERTICAL)
        setPadding(ui!!.dp(16f), ui.dp(10f), ui.dp(16f), ui.dp(8f))

        var header: LinearLayout? = ui.row()
        header!!.addView(ui.button("Back", ui.accent, ui.background, back))
        header.addView(ui.title(if (showRecent) "Places" else "Saved cities", 23f), ui.weight())
        addView(header, ui.block(0))

        input = EditText(ui.context)
        input.setSingleLine(true)
        input.setTextSize(16f)
        input.setTextColor(ui.ink)
        input.setHintTextColor(ui.muted)
        input.setHint("City or postal code")
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH)
        input.setInputType(
            (InputType.TYPE_CLASS_TEXT
                    or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        )
        input.setFilters(arrayOf<InputFilter>(LengthFilter(85)))
        input.setMinHeight(ui.dp(53f))
        input.setPadding(ui.dp(16f), ui.dp(8f), ui.dp(16f), ui.dp(8f))
        input.setBackground(ui.shape(ui.surface, 18f, ui.line))
        addView(input, ui.block(8))

        var scroll: ScrollView = ScrollView(ui.context)
        scroll.setVerticalScrollBarEnabled(false)
        results = ui.column()
        results.setPadding(0, 0, 0, ui.dp(14f))
        scroll.addView(results, FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP))
        var scrollParams: LayoutParams = LayoutParams(Ui.MATCH, 0, 1f)
        scrollParams.topMargin = ui.dp(10f)
        addView(scroll, scrollParams)
        showSaved(nearby)

        input.addTextChangedListener(object : TextWatcher {
            public override fun beforeTextChanged(
                text: CharSequence,
                start: Int,
                count: Int,
                after: Int
            ) {
            }

            public override fun afterTextChanged(text: Editable) {}
            public override fun onTextChanged(
                text: CharSequence,
                start: Int,
                before: Int,
                count: Int
            ) {
                queue(text.toString().trim({ it <= ' ' }), false, nearby)
            }
        })
        input.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) {
                queue(input.text.toString().trim { it <= ' ' }, true, nearby)
                hideKeyboard()
                true
            } else {
                false
            }
        }
        if (!showRecent) {
            isFocusableInTouchMode = true
            requestFocus()
        } else {
            input.requestFocus()
            main.postDelayed({
                if (!closed) {
                    keyboard()?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
                }
            }, 120L)
        }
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
                ui!!.text("Enter at least two characters.", 14f, ui.muted, false),
                ui.block(8)
            )
            return
        }
        results.addView(ui!!.text("Searching places…", 14f, ui.muted, false), ui.block(8))
        // Debounce typing and discard replies from searches that the user has since edited or closed.
        var request: Int = version
        pending = Runnable({
            active = worker.submit(Runnable({
                try {
                    var places: List<Place?>? = client.search(query)
                    main.post(Runnable({ showResults(request, query, places) }))
                } catch (exception: Exception) {
                    main.post(Runnable({
                        if (!closed && request == version) {
                            results.removeAllViews()
                            results.addView(
                                ui.text(
                                    "Search is unavailable. Check your connection.",
                                    14f, ui.muted, false
                                ), ui.block(8)
                            )
                            results.addView(
                                ui.button("Try again", ui.accent, ui.surface,
                                    Runnable({ queue(query, true, nearby) })
                                ), ui.block(8)
                            )
                        }
                    }))
                }
            }))
        })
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
                    "No places found for “" + query + "”.",
                    14f, ui.muted, false
                ), ui.block(8)
            )
        } else {
            for (place: Place? in places) {
                addPlace(place)
            }
        }
    }

    private fun showSaved(nearby: Runnable) {
        results!!.removeAllViews()
        results.addView(ui!!.button("Use my location", ui.accent, ui.surface, nearby), ui.block(0))

        var favorites: List<Place?>? = store!!.favorites()
        var listed: MutableSet<String?> = HashSet<String?>()
        if (!favorites!!.isEmpty()) {
            results.addView(ui.title("Saved places", 17f), ui.block(17))
            for (place: Place? in favorites) {
                listed.add(place!!.id)
                addPlace(place)
            }
        }
        if (!showRecent) {
            return
        }
        var recents: MutableList<Place?>? = store.recents()
        recents!!.removeIf(Predicate<Place?>({ place: Place? -> listed.contains(place!!.id) }))
        if (!recents.isEmpty()) {
            results.addView(ui.title("Recent searches", 17f), ui.block(17))
            for (place: Place? in recents) {
                addPlace(place)
            }
        }
    }

    private fun addPlace(place: Place?) {
        var label: String? = if (place!!.subtitle.trim({ it <= ' ' }).isEmpty()
        ) place.name else place.name + "\n" + place.subtitle
        var result: TextView? =
            ui!!.button(label, ui.ink, ui.surface, Runnable({ choose.accept(place) }))
        result!!.setGravity(Gravity.START or Gravity.CENTER_VERTICAL)
        result.setMinHeight(ui.dp(56f))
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
        var keyboard: InputMethodManager? = keyboard()
        if (keyboard != null) {
            keyboard.hideSoftInputFromWindow(input.getWindowToken(), 0)
        }
    }

    private fun keyboard(): InputMethodManager? {
        return getContext().getSystemService<InputMethodManager>(InputMethodManager::class.java)
    }
}
