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
        get() {
            return (id == "device")
        }

    fun cacheKey(): String {
        return if (this.isDevice) String.format(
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
            var name: String = result.getString("name")
            var region: String = result.optString("admin1")
            var country: String = result.optString("country")
            var subtitle: String =
                if ((region.trim({ it <= ' ' }).isEmpty() || region.equals(name, ignoreCase = true)
                            || region.equals(country, ignoreCase = true))
                ) country else region + (if (country.trim({ it <= ' ' })
                        .isEmpty()
                ) "" else ", " + country)
            var latitude: Double = result.getDouble("latitude")
            var longitude: Double = result.getDouble("longitude")
            return Place("geo:" + result.getLong("id"), name, subtitle, latitude, longitude)
        }

        // Round device coordinates before saving the place or using it in a forecast request.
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
