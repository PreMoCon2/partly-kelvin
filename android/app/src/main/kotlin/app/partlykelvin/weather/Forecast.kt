package app.partlykelvin.weather

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
internal data class Forecast(
    val localTime: LocalDateTime,
    val now: Now,
    val hours: List<Hour>,
    val days: List<Day>
) {
    internal data class Now(
        val temperature: Double, val feelsLike: Double, val code: Int, val daylight: Boolean,
        val humidity: Double, val wind: Double, val gust: Double, val direction: Double,
        val pressure: Double, val visibility: Double, val uv: Double
    )
    internal data class Hour(
        val time: LocalDateTime,
        val temperature: Double,
        val code: Int,
        val daylight: Boolean,
        val rain: Int
    )
    internal data class Day(
        val date: LocalDate,
        val code: Int,
        val low: Double,
        val high: Double,
        val rainChance: Int,
        val rainAmount: Double,
        val uv: Double,
        val sunrise: LocalDateTime?,
        val sunset: LocalDateTime?
    )

    companion object {
        @kotlin.Throws(JSONException::class)
        fun fromJson(forecast: JSONObject): Forecast {
            var current: JSONObject = forecast.getJSONObject("current")
            var localTime: LocalDateTime? = time(current.optString("time"))
            var temperature: Double = current.optDouble("temperature_2m")
            if (localTime == null || !java.lang.Double.isFinite(temperature)) {
                throw JSONException("Missing current weather")
            }
            var now: Now = Now(
                temperature, current.optDouble("apparent_temperature"),
                current.optInt("weather_code", -1), current.optInt("is_day", 1) == 1,
                current.optDouble("relative_humidity_2m"), current.optDouble("wind_speed_10m"),
                current.optDouble("wind_gusts_10m"), current.optDouble("wind_direction_10m"),
                current.optDouble("pressure_msl"), current.optDouble("visibility"),
                current.optDouble("uv_index")
            )

            var hours: List<Hour> = readHours(forecast.optJSONObject("hourly"), localTime)
            var days: List<Day> = readDays(forecast.optJSONObject("daily"))
            return Forecast(localTime, now, hours, days)
        }

        private fun readHours(hourly: JSONObject?, localTime: LocalDateTime): List<Hour> {
            var result: MutableList<Hour> = ArrayList<Hour>()
            var times: JSONArray? = array(hourly, "time")
            if (times == null) {
                return result
            }
            // The current conditions get their own Now tile. Start hourly entries at the next hour in the city’s local time.
            var firstFutureHour: LocalDateTime? =
                localTime.truncatedTo(ChronoUnit.HOURS).plusHours(1)
            var index: Int = 0
            while (index < times.length() && result.size < 23) {
                var dateTime: LocalDateTime? = time(times.optString(index))
                if (dateTime == null || dateTime.isBefore(firstFutureHour)) {
                    index++
                    continue
                }
                result.add(
                    Hour(
                        dateTime, number(hourly, "temperature_2m", index),
                        integer(hourly, "weather_code", index, -1),
                        integer(hourly, "is_day", index, 1) == 1,
                        integer(hourly, "precipitation_probability", index, -1)
                    )
                )
                index++
            }
            return result
        }

        private fun readDays(daily: JSONObject?): List<Day> {
            var result: MutableList<Day> = ArrayList<Day>()
            var dates: JSONArray? = array(daily, "time")
            if (dates == null) {
                return result
            }
            for (index in 0 until dates.length()) {
                var date: LocalDate
                try {
                    date = LocalDate.parse(dates.optString(index))
                } catch (exception: DateTimeException) {
                    continue
                }
                result.add(
                    Day(
                        date,
                        integer(daily, "weather_code", index, -1),
                        number(daily, "temperature_2m_min", index),
                        number(daily, "temperature_2m_max", index),
                        integer(daily, "precipitation_probability_max", index, -1),
                        number(daily, "precipitation_sum", index),
                        number(daily, "uv_index_max", index),
                        time(string(daily, "sunrise", index)),
                        time(string(daily, "sunset", index))
                    )
                )
            }
            return result
        }

        fun condition(code: Int, daylight: Boolean): String {
            return when (code) {
                0 -> if (daylight) "Sunny" else "Clear night"
                1 -> "Mostly clear"
                2 -> "Partly cloudy"
                3 -> "Overcast"
                45, 48 -> "Foggy"
                51, 53, 55 -> "Drizzle"
                56, 57 -> "Freezing drizzle"
                61 -> "Light rain"
                63 -> "Rain"
                65 -> "Heavy rain"
                66, 67 -> "Freezing rain"
                71, 73, 75, 77 -> "Snow"
                80, 81, 82 -> "Rain showers"
                85, 86 -> "Snow showers"
                95, 96, 99 -> "Thunderstorms"
                else -> "Conditions unavailable"
            }
        }

        private fun array(`object`: JSONObject?, key: String): JSONArray? {
            return if (`object` == null) null else `object`.optJSONArray(key)
        }

        private fun number(`object`: JSONObject?, key: String, index: Int): Double {
            var values: JSONArray? = array(`object`, key)
            return if (values == null) Double.NaN else values.optDouble(index, Double.NaN)
        }

        private fun integer(`object`: JSONObject?, key: String, index: Int, fallback: Int): Int {
            var values: JSONArray? = array(`object`, key)
            return if (values == null) fallback else values.optInt(index, fallback)
        }

        private fun string(`object`: JSONObject?, key: String, index: Int): String {
            var values: JSONArray? = array(`object`, key)
            return if (values == null) "" else values.optString(index, "")
        }

        private fun time(text: String): LocalDateTime? {
            try {
                return LocalDateTime.parse(text)
            } catch (exception: DateTimeException) {
                return null
            }
        }
    }
}
