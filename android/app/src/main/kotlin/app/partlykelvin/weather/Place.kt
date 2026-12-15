package app.partlykelvin.weather

import org.json.JSONException
import org.json.JSONObject
import java.util.Locale
internal data class Place(
    val id: String,
    val name: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double
) {
    val isDevice: Boolean
        get() = id == "device"

    fun cacheKey(): String {
        return if (isDevice) String.format(
            Locale.ROOT,
            "device:%.2f,%.2f",
            latitude,
            longitude
        ) else id
    }

    @kotlin.Throws(JSONException::class)
    fun toJson(): JSONObject {
        return JSONObject()
            .put("id", id)
            .put("name", name)
            .put("subtitle", subtitle)
            .put("latitude", latitude)
            .put("longitude", longitude)
    }

    companion object {
        @kotlin.Throws(JSONException::class)
        fun fromSearch(result: JSONObject): Place {
            val name = result.getString("name")
            val region = result.optString("admin1")
            val country = result.optString("country")
            val subtitle =
                if (region.trim { it <= ' ' }.isEmpty() || region.equals(name, ignoreCase = true)
                    || region.equals(country, ignoreCase = true)
                ) country else region + (if (country.trim { it <= ' ' }
                        .isEmpty()) "" else ", $country")
            val latitude = result.getDouble("latitude")
            val longitude = result.getDouble("longitude")
            return Place("geo:" + result.getLong("id"), name, subtitle, latitude, longitude)
        }

        fun nearby(latitude: Double, longitude: Double): Place {
            return Place(
                "device", "My location", "Approximate location",
                Math.round(latitude * 100) / 100.0, Math.round(longitude * 100) / 100.0
            )
        }

        @kotlin.Throws(JSONException::class)
        fun fromJson(json: JSONObject): Place {
            return Place(
                json.getString("id"), json.getString("name"), json.optString("subtitle"),
                json.getDouble("latitude"), json.getDouble("longitude")
            )
        }
    }
}
