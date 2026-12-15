package app.partlykelvin.weather

internal enum class Appearance private constructor(val label: String) {
    LIGHT("Light"),
    DARK("Dark");

    val isDark: Boolean
        get() {
            return this == DARK
        }

    companion object {
        fun restore(value: String?): Appearance {
            return if ((DARK.name == value)) DARK else LIGHT
        }
    }
}
