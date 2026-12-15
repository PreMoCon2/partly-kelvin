package app.partlykelvin.weather

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.View.OnClickListener
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import app.partlykelvin.weather.WeatherStore.Cached
import java.text.DateFormat
import java.util.Date
import java.util.function.Consumer

@SuppressLint("ViewConstructor") // Constructed with screen data.
internal class ForecastScreen(
    private val ui: Ui,
    private val state: State,
    private val actions: Actions
) : ScrollView(ui.context) {
    internal data class Actions(
        val home: Runnable, val search: Runnable, val locate: Runnable, val refresh: Runnable,
        val save: Runnable, val units: Consumer<View>, val attribution: Runnable
    )
    internal data class State(
        val place: Place?,
        val weather: Cached?,
        val unit: TemperatureUnit,
        val favorite: Boolean,
        val locating: Boolean,
        val loading: Boolean,
        val locationMessage: String?,
        val error: String?
    )

    init {
        var content: LinearLayout = ui.content(this)

        var header: LinearLayout? = ui.row()
        header!!.addView(ui.button("‹ Home", ui.accent, ui.background, actions.home))
        header.addView(ui.title("Forecast", 22f), ui.weight())
        var units: TextView? =
            ui.button(state.unit.symbol + "  ▾", ui.accent, ui.surface, Runnable({}))
        units!!.setOnClickListener(OnClickListener({ t: View -> actions.units.accept(t) }))
        units.setContentDescription("Temperature units, " + state.unit.title)
        header.addView(units)
        content.addView(header, ui.block(0))

        var search: TextView? =
            ui.button("Search city or postal code", ui.muted, ui.surface, actions.search)
        search!!.setGravity(Gravity.START or Gravity.CENTER_VERTICAL)
        content.addView(search, ui.block(9))
        content.addView(placeActions(), ui.block(7))
        if (state.locationMessage != null) {
            content.addView(ui.text(state.locationMessage, 13f, ui.muted, true), ui.block(8))
        }

        if (state.weather != null) {
            appendForecast(content)
        } else if (state.error != null) {
            content.addView(statusCard("Forecast unavailable", state.error), ui.block(12))
        } else {
            content.addView(loading(), ui.block(12))
        }
        var credits: TextView? =
            ui.button("Weather data sources", ui.muted, ui.background, actions.attribution)
        credits!!.setGravity(Gravity.START or Gravity.CENTER_VERTICAL)
        content.addView(credits, ui.block(2))
    }

    private fun placeActions(): LinearLayout? {
        var row: LinearLayout? = ui.row()
        var location: TextView? = ui.button(
            if (state.locating) "Finding location…" else "Use my location",
            ui.accent, ui.background, actions.locate
        )
        location!!.setEnabled(!state.locating)
        row!!.addView(location, ui.weight())

        var refresh: TextView? = ui.button(
            if (state.loading) "Updating…" else "Refresh",
            ui.accent, ui.background, actions.refresh
        )
        refresh!!.setEnabled(!state.loading)
        row.addView(refresh)

        if (!state.place!!.isDevice) {
            var save: TextView? =
                ui.button(if (state.favorite) "★" else "☆", ui.accent, ui.background, actions.save)
            save!!.setTextSize(24f)
            save.setContentDescription(if (state.favorite) "Remove saved city" else "Save this city")
            row.addView(save, ui.fixed(48, 48))
        }
        return row
    }

    private fun loading(): LinearLayout? {
        var panel: LinearLayout? = ui.card()
        panel!!.addView(ui.title(state.place!!.name, 22f), ui.block(0))
        var row: LinearLayout? = ui.row()
        var progress: ProgressBar = ProgressBar(ui.context)
        progress.setIndeterminateTintList(ColorStateList.valueOf(ui.accent))
        row!!.addView(progress, ui.fixed(22, 22))
        var label: TextView? = ui.text("Loading forecast…", 14f, ui.muted, false)
        var params: LinearLayout.LayoutParams? = ui.weight()
        params!!.leftMargin = ui.dp(10f)
        row.addView(label, params)
        panel.addView(row, ui.block(14))
        return panel
    }

    private fun statusCard(title: String, text: String?): LinearLayout? {
        var panel: LinearLayout? = ui.card()
        panel!!.addView(ui.title(title, 17f), ui.block(0))
        panel.addView(ui.text(text, 13f, ui.muted, false), ui.block(6))
        panel.addView(ui.button("Try again", ui.accent, ui.soft, actions.refresh), ui.block(9))
        return panel
    }

    private fun appendForecast(content: LinearLayout) {
        val place = state.place ?: return
        val weather = state.weather ?: return
        if (state.error != null) {
            content.addView(
                statusCard("Refresh failed", "Showing the last saved forecast."),
                ui.block(9)
            )
        }
        ForecastView(ui, state.unit, weather.forecast, weather.airQuality)
            .appendTo(content, place)
        var updated: String = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(weather.loadedAt))
        content.addView(ui.text("Updated " + updated, 12f, ui.muted, false), ui.block(18))
    }
}
