package app.partlykelvin.weather

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
internal data class CityWeather(
    val temperature: Double,
    val code: Int,
    val daylight: Boolean,
    val updatedAt: Long
) {
    fun isFresh(now: Long, maxAge: Long): Boolean {
        return now >= updatedAt && now - updatedAt < maxAge
    }

    @kotlin.Throws(JSONException::class)
    fun toJson(): JSONObject {
        return JSONObject().put("temperature", temperature).put("code", code)
            .put("daylight", daylight).put("updated_at", updatedAt)
    }

    companion object {
        @kotlin.Throws(JSONException::class)
        fun fromBatch(
            payload: Any,
            places: List<Place?>,
            updatedAt: Long
        ): Map<String, CityWeather> {
            var replies: JSONArray
            if (payload is JSONArray) {
                replies = payload
            } else if (payload is JSONObject && places.size == 1) {
                replies = JSONArray().put(payload)
            } else {
                throw JSONException("Unexpected city overview response")
            }
            // The API returns results in request order. Check the count before matching results to saved cities.
            if (replies.length() != places.size) {
                throw JSONException("City overview did not return every requested location")
            }

            var cities: MutableMap<String, CityWeather> = LinkedHashMap<String, CityWeather>()
            for (index in places.indices) {
                var reply: JSONObject? = replies.optJSONObject(index)
                var current: JSONObject? =
                    if (reply == null) null else reply.optJSONObject("current")
                if (current != null && java.lang.Double.isFinite(current.optDouble("temperature_2m"))) {
                    cities.put(
                        places.get(index)!!.id, CityWeather(
                            current.optDouble("temperature_2m"), current.optInt("weather_code", -1),
                            current.optInt("is_day", 1) == 1, updatedAt
                        )
                    )
                }
            }
            return cities
        }

        fun restore(stored: String?): CityWeather? {
            try {
                var json: JSONObject = JSONObject(stored.orEmpty())
                var temperature: Double = json.getDouble("temperature")
                if (java.lang.Double.isFinite(temperature)) {
                    return CityWeather(
                        temperature, json.optInt("code", -1),
                        json.optBoolean("daylight", true), json.getLong("updated_at")
                    )
                }
            } catch (ignored: JSONException) {
                // Treat a missing or damaged overview as a cache miss.
            }
            return null
        }
    }
}
