package app.partlykelvin.weather

import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import app.partlykelvin.weather.Forecast.Day
import app.partlykelvin.weather.Forecast.Hour
import app.partlykelvin.weather.Forecast.Now
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal class ForecastView(
    private val ui: Ui,
    private val unit: TemperatureUnit,
    private val forecast: Forecast,
    private val airQuality: Int
) {
    fun appendTo(parent: LinearLayout, place: Place) {
        parent.addView(hero(place), ui.block(14))
        parent.addView(hourly(), ui.block(12))
        if (!forecast.days.isEmpty()) {
            parent.addView(daily(), ui.block(12))
        }
        parent.addView(ui.title("Weather details", 19f), ui.block(20))
        addDetails(parent)
    }

    private fun hero(place: Place): LinearLayout? {
        var now: Now = forecast.now
        var night: Boolean = ui.dark || !now.daylight
        var primary: Int = if (night) -0xf0b01 else ui.ink
        var secondary: Int = if (night) -0x2a1e01 else ui.muted
        var colors: IntArray? = if (night) intArrayOf(-0xdbc98c, -0xc8b062)
        else intArrayOf(-0x221601, -0x80501)
        var background: GradientDrawable =
            GradientDrawable(GradientDrawable.Orientation.TL_BR, colors)
        background.setCornerRadius(ui.dp(29f).toFloat())
        background.setStroke(ui.dp(1f), if (night) -0xbda660 else -0x281b02)

        var panel: LinearLayout? = ui.column()
        panel!!.setBackground(background)
        panel.setPadding(ui.dp(20f), ui.dp(17f), ui.dp(20f), ui.dp(19f))
        panel.addView(ui.text(place.name, 23f, primary, true), ui.block(0))
        if (!place.subtitle.trim({ it <= ' ' }).isEmpty()) {
            panel.addView(ui.text(place.subtitle, 13f, secondary, false), ui.block(5))
        }

        var readings: LinearLayout? = ui.row()
        var temperature: TextView? = ui.text(unit.format(now.temperature), 68f, primary, true)
        temperature!!.setLetterSpacing(-.065f)
        temperature.setAutoSizeTextTypeUniformWithConfiguration(
            35, 68, 1,
            TypedValue.COMPLEX_UNIT_SP
        )
        temperature.setMaxLines(1)
        readings!!.addView(temperature, LinearLayout.LayoutParams(0, ui.dp(83f), 1f))
        readings.addView(WeatherGlyph(ui, now.code, now.daylight), ui.fixed(92, 92))
        panel.addView(readings, ui.block(4))

        panel.addView(
            ui.text(Forecast.condition(now.code, now.daylight), 18f, primary, true),
            ui.block(0)
        )
        var values: MutableList<String?> = ArrayList<String?>()
        if (!forecast.days.isEmpty()) {
            var today: Day = forecast.days.get(0)
            if (java.lang.Double.isFinite(today.high)) {
                values.add("High " + unit.format(today.high))
            }
            if (java.lang.Double.isFinite(today.low)) {
                values.add("Low " + unit.format(today.low))
            }
        }
        if (java.lang.Double.isFinite(now.feelsLike)) {
            values.add("Feels like " + unit.format(now.feelsLike))
        }
        panel.addView(
            ui.text(java.lang.String.join("  ·  ", values), 13f, secondary, false),
            ui.block(8)
        )
        return panel
    }

    private fun hourly(): LinearLayout? {
        var panel: LinearLayout? = ui.card()
        panel!!.addView(ui.title("Hourly forecast", 19f), ui.block(0))
        var rainNote: HourNote? = nextRain()
        if (rainNote != null) {
            panel.addView(
                ui.text(
                    ("Precipitation chance " + rainNote.chance + "% at "
                            + CLOCK.format(rainNote.time)), 13f, ui.muted, false
                ), ui.block(6)
            )
        }

        var scroll: HorizontalScrollView = HorizontalScrollView(ui.context)
        scroll.setHorizontalScrollBarEnabled(false)
        scroll.setClipToPadding(false)
        var hours: LinearLayout? = ui.row()
        var now: Now = forecast.now
        hours!!.addView(hourTile("Now", now.temperature, now.code, now.daylight, -1, true))
        for (hour: Hour in forecast.hours) {
            hours.addView(
                hourTile(
                    HOUR.format(hour.time), hour.temperature, hour.code,
                    hour.daylight, hour.rain, false
                )
            )
        }
        scroll.addView(hours, FrameLayout.LayoutParams(Ui.WRAP, Ui.WRAP))
        panel.addView(scroll, ui.block(13))
        return panel
    }

    private fun hourTile(
        time: String, temperature: Double, code: Int, day: Boolean,
        rain: Int, current: Boolean
    ): View? {
        var tile: LinearLayout? = ui.column()
        tile!!.setGravity(Gravity.CENTER_HORIZONTAL)
        tile.setPadding(ui.dp(7f), ui.dp(11f), ui.dp(7f), ui.dp(10f))
        if (current) {
            tile.setBackground(ui.shape(if (ui.dark) ui.soft else -0x150f01, 16f))
        }
        var label: TextView? = ui.text(time, 12f, if (current) ui.accent else ui.muted, true)
        tile.addView(label)
        var glyphParams: LinearLayout.LayoutParams? = ui.fixed(33, 35)
        glyphParams!!.topMargin = ui.dp(4f)
        tile.addView(WeatherGlyph(ui, code, day), glyphParams)
        var value: TextView? = ui.text(unit.format(temperature), 14f, ui.ink, true)
        tile.addView(value)
        var chance: TextView? =
            ui.text(if (rain > 0) rain.toString() + "%" else "", 11f, ui.accent, true)
        chance!!.setMinHeight(ui.dp(15f))
        tile.addView(chance)
        tile.setContentDescription(
            (time + ", " + Forecast.condition(code, day) + ", "
                    + unit.format(temperature) + (if (rain >= 0) ", precipitation chance " + rain + " percent" else ""))
        )
        tile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES)
        for (index in 0 until tile.getChildCount()) {
            tile.getChildAt(index).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)
        }
        var params: LinearLayout.LayoutParams? = ui.fixed(68, Ui.WRAP)
        params!!.rightMargin = ui.dp(4f)
        tile.setLayoutParams(params)
        return tile
    }
    private data class HourNote(val time: LocalDateTime, val chance: Int)

    private fun nextRain(): HourNote? {
        for (hour: Hour in forecast.hours) {
            if (hour.rain >= 40) {
                return HourNote(hour.time, hour.rain)
            }
        }
        return null
    }

    private fun daily(): LinearLayout? {
        var panel: LinearLayout? = ui.card()
        panel!!.addView(ui.title(forecast.days.size.toString() + "-day forecast", 19f), ui.block(0))
        panel.addView(ui.text("Low and high · " + unit.title, 12f, ui.muted, false), ui.block(6))

        var coldest: Double = Double.POSITIVE_INFINITY
        var warmest: Double = Double.NEGATIVE_INFINITY
        for (day: Day in forecast.days) {
            if (java.lang.Double.isFinite(day.low)) {
                coldest = minOf(coldest, day.low)
            }
            if (java.lang.Double.isFinite(day.high)) {
                warmest = maxOf(warmest, day.high)
            }
        }

        for (index in forecast.days.indices) {
            var day: Day = forecast.days.get(index)
            var date: String = if (index == 0) "Today" else DAY.format(day.date)
            var row: LinearLayout? = ui.row()
            row!!.setMinimumHeight(ui.dp(47f))
            row.setBackground(
                RippleDrawable(
                    ColorStateList.valueOf(ui.ripple), null, ui.shape(ui.surface, 8f)
                )
            )
            var dayLabel: TextView? = ui.text(date, 14f, ui.ink, true)
            row.addView(dayLabel, ui.fixed(55, Ui.WRAP))
            row.addView(WeatherGlyph(ui, day.code, true), ui.fixed(29, 31))

            var rain: TextView? = ui.text(
                if (day.rainChance > 0) day.rainChance.toString() + "%" else "",
                11f,
                ui.accent,
                true
            )
            rain!!.setGravity(Gravity.CENTER)
            row.addView(rain, ui.fixed(37, Ui.WRAP))
            var low: TextView? = ui.text(unit.number(day.low), 14f, ui.muted, false)
            low!!.setGravity(Gravity.END)
            row.addView(low, ui.fixed(39, Ui.WRAP))
            var barParams: LinearLayout.LayoutParams = LinearLayout.LayoutParams(0, ui.dp(20f), 1f)
            barParams.leftMargin = ui.dp(6f)
            barParams.rightMargin = ui.dp(6f)
            row.addView(RangeBar(ui, coldest, warmest, day.low, day.high), barParams)

            row.addView(
                ui.text(unit.number(day.high), 14f, ui.ink, true),
                ui.fixed(37, Ui.WRAP)
            )
            row.setContentDescription(
                (date + ", " + Forecast.condition(day.code, true) + ", low "
                        + unit.format(day.low) + ", high " + unit.format(day.high)
                        + (if (day.rainChance >= 0) ", precipitation chance " + day.rainChance + " percent" else ""))
            )
            for (child in 0 until row.getChildCount()) {
                row.getChildAt(child)
                    .setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)
            }
            row.setFocusable(true)
            row.setOnClickListener(View.OnClickListener({ view: View? -> dayDetails(day) }))
            panel.addView(row, ui.block(if (index == 0) 7 else 0))
            if (index < forecast.days.size - 1) {
                var divider: View = View(ui.context)
                divider.setBackgroundColor(ui.line)
                panel.addView(divider, LinearLayout.LayoutParams(Ui.MATCH, ui.dp(1f)))
            }
        }
        return panel
    }

    private fun dayDetails(day: Day) {
        var message: String? = (Forecast.condition(day.code, true) + "\n\nHigh   "
                + unit.format(day.high) + "\nLow   " + unit.format(day.low)
                + "\nPrecipitation chance   " + percent(day.rainChance)
                + "\nPrecipitation total   " + precipitation(day.rainAmount)
                + "\nUV index peak   " + number(day.uv, "%.0f", "")
                + "\nSunrise   " + clock(day.sunrise) + "\nSunset   " + clock(day.sunset))
        AlertDialog.Builder(ui.context)
            .setTitle(FULL_DAY.format(day.date))
            .setMessage(message)
            .setPositiveButton("Done", null)
            .show()
    }

    private fun addDetails(parent: LinearLayout) {
        var metrics: MutableList<Metric> = ArrayList<Metric>()
        var now: Now = forecast.now
        var today: Day? = if (forecast.days.isEmpty()) null else forecast.days.get(0)
        metrics.add(Metric("Feels like", unit.format(now.feelsLike), "Apparent temperature"))
        metrics.add(Metric("Humidity", number(now.humidity, "%.0f", "%"), "Relative humidity"))
        metrics.add(
            Metric(
                "Wind", wind(now.wind) + direction(now.direction),
                if (java.lang.Double.isFinite(now.gust)) "Gusts " + wind(now.gust) else ""
            )
        )
        metrics.add(Metric("Visibility", distance(now.visibility), ""))
        if (today != null) {
            metrics.add(
                Metric(
                    "Precipitation", percent(today.rainChance),
                    "Today · " + precipitation(today.rainAmount)
                )
            )
        }
        metrics.add(
            Metric(
                "UV index", number(now.uv, "%.0f", ""),
                if (today == null) "" else "Today’s peak " + number(today.uv, "%.0f", "")
            )
        )
        metrics.add(Metric("Pressure", pressure(now.pressure), "Sea level"))
        metrics.add(
            Metric(
                "Air quality", if (airQuality >= 0) airQuality.toString() + " AQI" else "—",
                if (airQuality >= 0) airCategory(airQuality) + " · US scale" else "No estimate available"
            )
        )

        var index: Int = 0
        while (index < metrics.size) {
            var row: LinearLayout? = ui.row()
            row!!.setGravity(Gravity.TOP)
            row.addView(metric(metrics.get(index)), ui.weight())
            if (index + 1 < metrics.size) {
                var params: LinearLayout.LayoutParams? = ui.weight()
                params!!.leftMargin = ui.dp(8f)
                row.addView(metric(metrics.get(index + 1)), params)
            }
            parent.addView(row, ui.block(9))
            index += 2
        }
        if (today != null) {
            var sun: LinearLayout? = ui.card()
            sun!!.addView(ui.title("Sunrise and sunset", 18f), ui.block(0))
            var times: LinearLayout? = ui.row()
            times!!.addView(sunTime("Sunrise", today.sunrise), ui.weight())
            times.addView(sunTime("Sunset", today.sunset), ui.weight())
            sun.addView(times, ui.block(13))
            parent.addView(sun, ui.block(9))
        }
    }
    private data class Metric(val name: String, val value: String?, val detail: String)

    private fun metric(metric: Metric): LinearLayout? {
        var card: LinearLayout? = ui.card()
        card!!.setPadding(ui.dp(13f), ui.dp(13f), ui.dp(13f), ui.dp(13f))
        card.setMinimumHeight(ui.dp(105f))
        card.addView(ui.text(metric.name, 13f, ui.muted, true), ui.block(0))
        card.addView(ui.text(metric.value, 21f, ui.ink, true), ui.block(7))
        if (!metric.detail.isEmpty()) {
            card.addView(ui.text(metric.detail, 12f, ui.muted, false), ui.block(5))
        }
        return card
    }

    private fun sunTime(name: String, time: LocalDateTime?): LinearLayout? {
        var column: LinearLayout? = ui.column()
        column!!.addView(ui.text(name, 13f, ui.muted, true))
        column.addView(ui.text(clock(time), 21f, ui.ink, true), ui.block(5))
        return column
    }

    private fun wind(value: Double): String {
        return if (unit == TemperatureUnit.FAHRENHEIT
        ) number(value / 1.609344, "%.0f", " mph") else number(value, "%.0f", " km/h")
    }

    private fun distance(meters: Double): String {
        return if (unit == TemperatureUnit.FAHRENHEIT
        ) number(meters / 1609.344, "%.1f", " mi") else number(meters / 1000, "%.1f", " km")
    }

    private fun pressure(hpa: Double): String {
        return if (unit == TemperatureUnit.FAHRENHEIT
        ) number(hpa / 33.86389, "%.2f", " inHg") else number(hpa, "%.0f", " hPa")
    }

    private fun precipitation(mm: Double): String {
        return if (unit == TemperatureUnit.FAHRENHEIT
        ) number(mm / 25.4, "%.2f", " in") else number(mm, "%.1f", " mm")
    }

    private class RangeBar internal constructor(
        ui: Ui,
        private val min: Double,
        private val max: Double,
        private val low: Double,
        private val high: Double
    ) : View(ui.context) {
        private val paint: Paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val track: Int
        private val cool: Int
        private val warm: Int
        private var gradient: LinearGradient? = null

        init {
            track = ui.line
            cool = if (ui.dark) ui.accent else -0x91660a
            warm = ui.warm
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO)
        }

        protected override fun onSizeChanged(
            width: Int,
            height: Int,
            oldWidth: Int,
            oldHeight: Int
        ) {
            super.onSizeChanged(width, height, oldWidth, oldHeight)
            gradient = LinearGradient(
                0f, 0f, maxOf(1, width).toFloat(), 0f,
                cool, warm, Shader.TileMode.CLAMP
            )
        }

        protected override fun onDraw(canvas: Canvas) {
            var center: Float = getHeight() / 2f
            var radius: Float = getResources().getDisplayMetrics().density * 2.7f
            paint.setShader(null)
            paint.setColor(track)
            canvas.drawRoundRect(
                0f,
                center - radius,
                getWidth().toFloat(),
                center + radius,
                radius,
                radius,
                paint
            )
            if ((!java.lang.Double.isFinite(min) || !java.lang.Double.isFinite(max)
                        || !java.lang.Double.isFinite(low) || !java.lang.Double.isFinite(high) || (getWidth() == 0))
            ) {
                return
            }
            // Use the entire forecast range for every bar so temperatures can be compared across days.
            var range: Double = maxOf(max - min, 1.0)
            var left: Float = ((low - min) / range).toFloat() * maxOf(0f, width - radius * 2)
            var right: Float =
                (((high - min) / range).toFloat() * maxOf(0f, width - radius * 2) + radius * 2)
            paint.setShader(gradient)
            canvas.drawRoundRect(
                left,
                center - radius,
                right,
                center + radius,
                radius,
                radius,
                paint
            )
        }
    }

    companion object {
        private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
        private val HOUR: DateTimeFormatter = DateTimeFormatter.ofPattern("h a", Locale.US)
        private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.US)
        private val FULL_DAY: DateTimeFormatter =
            DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)

        private fun direction(degrees: Double): String {
            if (!java.lang.Double.isFinite(degrees)) {
                return ""
            }
            var points: Array<String> = arrayOf<String>("N", "NE", "E", "SE", "S", "SW", "W", "NW")
            return " " + points.get(Math.floorMod(Math.round(degrees / 45).toInt(), points.size))
        }

        private fun clock(time: LocalDateTime?): String {
            return if (time == null) "—" else CLOCK.format(time)
        }

        private fun percent(value: Int): String {
            return if (value >= 0) value.toString() + "%" else "—"
        }

        private fun number(value: Double, format: String, suffix: String): String {
            return if (java.lang.Double.isFinite(value)) String.format(
                Locale.getDefault(),
                format,
                value
            ) + suffix else "—"
        }

        private fun airCategory(index: Int): String {
            if (index <= 50) return "Good"
            if (index <= 100) return "Moderate"
            if (index <= 150) return "Unhealthy for sensitive groups"
            if (index <= 200) return "Unhealthy"
            if (index <= 300) return "Very unhealthy"
            return "Hazardous"
        }
    }
}
