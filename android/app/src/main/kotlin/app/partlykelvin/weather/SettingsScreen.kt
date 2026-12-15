package app.partlykelvin.weather

import android.R
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import java.util.function.Consumer

internal object SettingsScreen {
    fun create(
        ui: Ui?, appearance: Appearance?, unit: TemperatureUnit?,
        selectAppearance: Consumer<Appearance>, selectUnit: Consumer<View>,
        home: Runnable, about: Runnable
    ): ScrollView {
        var screen: ScrollView = ScrollView(ui!!.context)
        var content: LinearLayout? = ui.content(screen)
        content!!.addView(header(ui, "Home", "Settings", home), ui.block(0))

        var theme: LinearLayout? = ui.card()
        theme!!.addView(ui.title("Theme", 20f), ui.block(0))
        var modes: RadioGroup = RadioGroup(ui.context)
        modes.setOrientation(LinearLayout.VERTICAL)
        var ids: IntArray = IntArray(Appearance.entries.size)
        for (mode: Appearance in Appearance.entries) {
            var option: RadioButton = RadioButton(ui.context)
            option.setId(View.generateViewId())
            ids[mode.ordinal] = option.id
            option.setText(mode.label)
            option.setTextSize(16f)
            option.setTextColor(ui.ink)
            option.setButtonTintList(
                ColorStateList(
                    arrayOf<IntArray>(intArrayOf(R.attr.state_checked), intArrayOf()),
                    intArrayOf(ui.accent, ui.muted)
                )
            )
            option.setMinHeight(ui.dp(48f))
            modes.addView(option, RadioGroup.LayoutParams(Ui.MATCH, Ui.WRAP))
        }
        // Set the saved choice before registering the listener so opening Settings does not recreate the screen.
        modes.check(ids[appearance!!.ordinal])
        modes.setOnCheckedChangeListener { _, checkedId ->
            Appearance.entries.firstOrNull { ids[it.ordinal] == checkedId }
                ?.let { selectAppearance.accept(it) }
        }
        theme.addView(modes, ui.block(4))
        content.addView(theme, ui.block(12))

        var units: TextView? =
            ui.button("Temperature unit · " + unit!!.title, ui.ink, ui.surface, Runnable({}))
        units!!.setGravity(Gravity.START or Gravity.CENTER_VERTICAL)
        units.setOnClickListener(View.OnClickListener({ t: View -> selectUnit.accept(t) }))
        content.addView(units, ui.block(10))

        var aboutButton: TextView? = ui.button("About Partly Kelvin", ui.ink, ui.surface, about)
        aboutButton!!.setGravity(Gravity.START or Gravity.CENTER_VERTICAL)
        content.addView(aboutButton, ui.block(10))
        return screen
    }

    fun about(
        ui: Ui?,
        version: String?,
        backLabel: String,
        back: Runnable,
        openSource: Consumer<String>
    ): ScrollView {
        var screen: ScrollView = ScrollView(ui!!.context)
        var content: LinearLayout? = ui.content(screen)
        content!!.addView(header(ui, backLabel, "About", back), ui.block(0))

        var summary: LinearLayout? = ui.card()
        var mark: ImageView? = ui.mark()
        summary!!.addView(mark, ui.fixed(84, 84))
        summary.addView(ui.title("Partly Kelvin", 23f), ui.block(0))
        if (!version.isNullOrEmpty()) {
            summary.addView(ui.text("Version " + version, 13f, ui.muted, false), ui.block(5))
        }
        summary.addView(
            ui.text("A weather app that defaults to Kelvin.", 15f, ui.ink, false),
            ui.block(9)
        )
        content.addView(summary, ui.block(12))

        var sources: LinearLayout? = ui.card()
        sources!!.addView(ui.title("Weather data sources", 19f), ui.block(0))
        addSource(ui, sources, "Forecasts · Open-Meteo", "https://open-meteo.com/", openSource)
        addSource(ui, sources, "Place search · GeoNames", "https://www.geonames.org/", openSource)
        addSource(
            ui, sources, "Air quality · CAMS and Open-Meteo",
            "https://open-meteo.com/en/docs/air-quality-api", openSource
        )
        content.addView(sources, ui.block(12))

        var privacy: LinearLayout? = ui.card()
        privacy!!.addView(ui.title("Location and privacy", 19f), ui.block(0))
        privacy.addView(
            ui.text(
                ("Saved places and preferences stay on this device. Search terms and "
                        + "forecast coordinates go to Open-Meteo. Sharing your approximate location is optional."),
                14f, ui.muted, false
            ), ui.block(9)
        )
        content.addView(privacy, ui.block(12))
        return screen
    }

    private fun header(ui: Ui?, back: String, title: String, onBack: Runnable): LinearLayout? {
        var row: LinearLayout? = ui!!.row()
        row!!.addView(ui.button("‹ " + back, ui.accent, ui.background, onBack))
        var heading: TextView? = ui.title(title, 23f)
        row.addView(heading, ui.weight())
        return row
    }

    private fun addSource(
        ui: Ui?, group: LinearLayout?, title: String, url: String,
        onOpen: Consumer<String>
    ) {
        var row: TextView? =
            ui!!.button(title, ui.accent, ui.soft, Runnable({ onOpen.accept(url) }))
        row!!.setGravity(Gravity.START or Gravity.CENTER_VERTICAL)
        group!!.addView(row, ui.block(6))
    }
}
