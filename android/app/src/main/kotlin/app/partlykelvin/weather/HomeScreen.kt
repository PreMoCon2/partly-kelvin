package app.partlykelvin.weather

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import app.partlykelvin.weather.WeatherStore.Cached
import java.text.DateFormat
import java.util.Date
import java.util.function.Consumer

@SuppressLint("ViewConstructor") // Constructed in code with its screen dependencies.
internal class HomeScreen(
    private val ui: Ui,
    private val state: State,
    private val actions: Actions
) : ScrollView(
    ui.context
) {
    internal data class Actions(
        val search: Runnable, val locate: Runnable, val refresh: Runnable, val save: Runnable,
        val units: Consumer<View>, val attribution: Runnable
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
        isVerticalScrollBarEnabled = false

        val content = ui.column()
        content.setPadding(ui.dp(16f), ui.dp(5f), ui.dp(16f), ui.dp(20f))
        val width = ui.context.resources.configuration.screenWidthDp
        addView(
            content, LayoutParams(
                if (width > 645) ui.dp(645f) else Ui.MATCH,
                Ui.WRAP, Gravity.CENTER_HORIZONTAL
            )
        )

        content.addView(header(), ui.block(0))
        val search = ui.button(
            "Search city or postal code",
            Ui.MUTED,
            Ui.WHITE,
            actions.search
        )
        search.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        content.addView(search, ui.block(9))

        if (state.place != null) {
            content.addView(placeActions(), ui.block(7))
        }
        if (state.locationMessage != null) {
            content.addView(
                ui.text(state.locationMessage, 13f, Ui.MUTED, true),
                ui.block(8)
            )
        }

        if (state.place == null) {
            content.addView(welcome(), ui.block(18))
        } else if (state.weather != null) {
            appendForecast(content)
        } else if (state.error != null) {
            content.addView(statusCard("Forecast unavailable", state.error), ui.block(12))
        } else {
            content.addView(loading(), ui.block(12))
        }
        val credits = ui.button(
            "Weather data sources",
            Ui.MUTED,
            Ui.ICE,
            actions.attribution
        )
        credits.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        content.addView(credits, ui.block(2))
    }

    private fun header(): LinearLayout {
        val header = ui.row()
        header.addView(mark(), ui.fixed(39, 39))
        val name = ui.title(ui.context.getString(R.string.app_name), 21f)
        name.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        header.addView(name, ui.weight())
        val units = ui.button(state.unit!!.symbol + "  ▾", Ui.BLUE, Ui.WHITE) {}
        units.setOnClickListener { t: View -> actions.units.accept(t) }
        units.contentDescription = "Temperature units, " + state.unit.title
        header.addView(units, ui.fixed(Ui.WRAP, Ui.WRAP))
        return header
    }

    private fun placeActions(): LinearLayout {
        val row = ui.row()
        val location = ui.button(
            if (state.locating) "Finding location…" else "Use my location",
            Ui.BLUE, Ui.ICE, actions.locate
        )
        location.isEnabled = !state.locating
        row.addView(location, ui.weight())

        val refresh = ui.button(
            if (state.loading) "Updating…" else "Refresh",
            Ui.BLUE, Ui.ICE, actions.refresh
        )
        refresh.isEnabled = !state.loading
        row.addView(refresh, ui.fixed(Ui.WRAP, Ui.WRAP))

        if (!state.place!!.isDevice) {
            val save = ui.button(
                if (state.favorite) "★" else "☆",
                Ui.BLUE,
                Ui.ICE,
                actions.save
            )
            save.textSize = 24f
            save.contentDescription =
                if (state.favorite) "Remove saved place" else "Save this place"
            row.addView(save, ui.fixed(48, 48))
        }
        return row
    }

    private fun welcome(): LinearLayout {
        val card = ui.card()
        card.gravity = Gravity.CENTER_HORIZONTAL
        card.setPadding(ui.dp(20f), ui.dp(24f), ui.dp(20f), ui.dp(22f))
        card.addView(mark(), ui.fixed(105, 105))
        val heading = ui.title("Your weather in Kelvin", 24f)
        heading.gravity = Gravity.CENTER
        card.addView(heading, ui.block(2))
        val description = ui.text(
            "Search for a city or see the forecast near you.",
            15f, Ui.MUTED, false
        )
        description.gravity = Gravity.CENTER
        card.addView(description, ui.block(8))
        val locate = ui.button(
            if (state.locating) "Finding location…" else "Use my location",
            Ui.WHITE, Ui.BLUE, actions.locate
        )
        locate.isEnabled = !state.locating
        card.addView(locate, ui.block(17))
        return card
    }

    private fun loading(): LinearLayout {
        val panel = ui.card()
        panel.addView(ui.title(state.place!!.name, 22f), ui.block(0))
        val row = ui.row()
        val progress = ProgressBar(ui.context)
        progress.indeterminateTintList = ColorStateList.valueOf(Ui.BLUE)
        row.addView(progress, ui.fixed(22, 22))
        val label = ui.text("Loading forecast…", 14f, Ui.MUTED, false)
        val params = ui.weight()
        params.leftMargin = ui.dp(10f)
        row.addView(label, params)
        panel.addView(row, ui.block(14))
        return panel
    }

    private fun statusCard(title: String, text: String?): LinearLayout {
        val panel = ui.card()
        panel.addView(ui.title(title, 17f), ui.block(0))
        panel.addView(ui.text(text, 13f, Ui.MUTED, false), ui.block(6))
        panel.addView(
            ui.button("Try again", Ui.BLUE, Ui.SOFT, actions.refresh),
            ui.block(9)
        )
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
        val updated = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(weather.loadedAt))
        content.addView(
            ui.text("Updated $updated", 12f, Ui.MUTED, false),
            ui.block(18)
        )
    }

    private fun mark(): ImageView {
        val mark = ImageView(ui.context)
        mark.setImageResource(R.drawable.kelvin_mark)
        mark.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        return mark
    }
}
