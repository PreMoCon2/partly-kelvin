package app.partlykelvin.weather

import android.annotation.SuppressLint
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.function.Consumer

@SuppressLint("ViewConstructor") // Constructed with screen data.
internal class HomeScreen(
    private val ui: Ui?,
    private val state: State,
    private val actions: Actions
) : ScrollView(ui!!.context) {
    internal data class CityCard(val place: Place?, val weather: CityWeather?, val stale: Boolean)
    internal data class State(
        val cities: List<CityCard?>?, val unit: TemperatureUnit?, val locating: Boolean,
        val refreshing: Boolean, val updateMessage: String?, val locationMessage: String?
    )
    internal data class Actions(
        val settings: Runnable,
        val search: Runnable,
        val savedPlaces: Runnable,
        val locate: Runnable,
        val refresh: Runnable,
        val attribution: Runnable,
        val openForecast: Consumer<Place?>
    )

    private var cityStrip: HorizontalScrollView? = null

    init {
        var content: LinearLayout? = ui!!.content(this)

        var header: LinearLayout? = ui.row()
        header!!.addView(ui.mark(), ui.fixed(40, 40))
        var title: TextView? = ui.title(ui.context.getString(R.string.app_name), 23f)
        header.addView(title, ui.weight())
        var settings: TextView? = ui.button("⚙", ui.accent, ui.surface, actions.settings)
        settings!!.setTextSize(22f)
        settings.setContentDescription("Settings")
        header.addView(settings, ui.fixed(48, 48))
        content!!.addView(header, ui.block(0))

        var search: TextView? =
            ui.button("Search city or postal code", ui.muted, ui.surface, actions.search)
        search!!.setGravity(Gravity.START or Gravity.CENTER_VERTICAL)
        content.addView(search, ui.block(11))

        content.addView(savedCitiesHeader(), ui.block(17))
        if (state.cities!!.isEmpty()) {
            var empty: LinearLayout? = ui.card()
            empty!!.addView(
                ui.text(
                    "Star a city from its forecast to see it here.",
                    15f, ui.muted, false
                )
            )
            content.addView(empty, ui.block(7))
        } else {
            content.addView(savedCities(), ui.block(7))
            if (state.updateMessage != null) {
                content.addView(ui.text(state.updateMessage, 13f, ui.muted, false), ui.block(10))
            }
        }

        var locate: TextView? = ui.button(
            if (state.locating) "Finding location…" else "Use my location",
            ui.onAccent, ui.accent, actions.locate
        )
        locate!!.setEnabled(!state.locating)
        content.addView(locate, ui.block(18))
        if (state.locationMessage != null) {
            content.addView(ui.text(state.locationMessage, 13f, ui.muted, true), ui.block(9))
        }

        var credits: TextView? =
            ui.button("Weather data sources", ui.muted, ui.background, actions.attribution)
        credits!!.setGravity(Gravity.START or Gravity.CENTER_VERTICAL)
        content.addView(credits, ui.block(3))
    }

    private fun savedCitiesHeader(): LinearLayout? {
        var header: LinearLayout? = ui!!.row()
        header!!.addView(ui.title("Saved cities", 21f), ui.weight())
        if (!state.cities!!.isEmpty()) {
            var refresh: TextView? = ui.button(
                if (state.refreshing) "Updating…" else "Refresh",
                ui.accent, ui.background, actions.refresh
            )
            refresh!!.setEnabled(!state.refreshing)
            header.addView(refresh)
            if (state.cities.size > 1) {
                header.addView(ui.button("View all", ui.accent, ui.background, actions.savedPlaces))
            }
        }
        return header
    }

    private fun savedCities(): HorizontalScrollView {
        // Keep the row compact on Home. Every saved city remains reachable by swiping.
        val strip = HorizontalScrollView(ui!!.context)
        cityStrip = strip
        strip.isHorizontalScrollBarEnabled = false
        var cards: LinearLayout? = ui.row()
        cards!!.setGravity(Gravity.TOP)
        for (city: CityCard? in state.cities!!) {
            var position: LinearLayout.LayoutParams? = ui.fixed(178, Ui.WRAP)
            position!!.rightMargin = ui.dp(9f)
            cards.addView(cityCard(city), position)
        }
        strip.addView(cards, LayoutParams(Ui.WRAP, Ui.WRAP))
        return strip
    }

    private fun cityCard(city: CityCard?): LinearLayout? {
        var place: Place? = city!!.place
        var reading: CityWeather? = city.weather
        var card: LinearLayout? = ui!!.column()
        ui.clickable(card, ui.surface, 22f, Runnable({ actions.openForecast.accept(place) }))
        card!!.setPadding(ui.dp(14f), ui.dp(13f), ui.dp(14f), ui.dp(13f))

        var title: TextView? = ui.text(place!!.name, 18f, ui.ink, true)
        title!!.setMaxLines(1)
        title.setEllipsize(TextUtils.TruncateAt.END)
        card.addView(title, ui.block(0))

        var subtitle: TextView? = ui.text(place.subtitle, 12f, ui.muted, false)
        subtitle!!.setMaxLines(1)
        subtitle.setEllipsize(TextUtils.TruncateAt.END)
        subtitle.setMinHeight(ui.dp(15f))
        card.addView(subtitle, ui.block(4))

        var temperature: String =
            if (reading == null) "—" else state.unit!!.format(reading.temperature)
        var condition: String =
            if (reading == null) "Open forecast" else Forecast.condition(
                reading.code,
                reading.daylight
            )
        var weatherRow: LinearLayout? = ui.row()
        var value: TextView? = ui.text(temperature, 27f, ui.ink, true)
        value!!.setMaxLines(1)
        value.setAutoSizeTextTypeUniformWithConfiguration(
            16, 27, 1,
            TypedValue.COMPLEX_UNIT_SP
        )
        weatherRow!!.addView(value, LinearLayout.LayoutParams(0, ui.dp(43f), 1f))
        if (reading != null) {
            weatherRow.addView(
                WeatherGlyph(ui, reading.code, reading.daylight),
                ui.fixed(40, 40)
            )
        }
        card.addView(weatherRow, ui.block(5))
        var note: TextView? =
            ui.text(if (city.stale) "Last saved reading" else condition, 12f, ui.muted, false)
        note!!.setMaxLines(1)
        note.setEllipsize(TextUtils.TruncateAt.END)
        card.addView(note, ui.block(4))

        card.setContentDescription(
            (place.name + ", " + place.subtitle + ", "
                    + temperature + ", " + condition + (if (city.stale) ", last saved reading" else ""))
        )
        for (child in 0 until card.getChildCount()) {
            card.getChildAt(child)
                .setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)
        }
        return card
    }

    fun citiesScrollX(): Int {
        return if (cityStrip == null) 0 else cityStrip!!.getScrollX()
    }

    fun scrollCitiesTo(x: Int) {
        if (cityStrip != null) {
            cityStrip!!.post(Runnable({ cityStrip!!.scrollTo(x, 0) }))
        }
    }
}
