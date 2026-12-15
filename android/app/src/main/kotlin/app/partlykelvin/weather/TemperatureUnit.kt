package app.partlykelvin.weather

internal enum class TemperatureUnit private constructor(val symbol: String, val title: String) {
    KELVIN("K", "Kelvin"),
    CELSIUS("°C", "Celsius"),
    FAHRENHEIT("°F", "Fahrenheit");

    // Keep API and cached readings in Celsius and convert only when formatting the display.
    fun fromCelsius(value: Double): Double {
        return when (this) {
            KELVIN -> value + 273.15
            CELSIUS -> value
            FAHRENHEIT -> value * 9 / 5 + 32
        }
    }

    fun number(celsius: Double): String {
        return if (java.lang.Double.isFinite(celsius)) Math.round(fromCelsius(celsius))
            .toString() else "—"
    }

    fun format(celsius: Double): String {
        if (!java.lang.Double.isFinite(celsius)) {
            return "—"
        }
        return number(celsius) + (if (this == KELVIN) " " else "") + symbol
    }

    companion object {
        fun restore(name: String?): TemperatureUnit {
            for (unit: TemperatureUnit in TemperatureUnit.entries) {
                if ((unit.name == name)) {
                    return unit
                }
            }
            return KELVIN
        }
    }
}
