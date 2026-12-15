package app.partlykelvin.weather

import android.net.Uri
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

internal class WeatherClient {
    @kotlin.Throws(IOException::class, JSONException::class)
    fun search(query: String?): List<Place> {
        val uri = Uri.parse(GEOCODING).buildUpon()
            .appendQueryParameter("name", query)
            .appendQueryParameter("count", "12")
            .appendQueryParameter("language", "en")
            .build()
        val results = get(uri).optJSONArray("results")
        val places: MutableList<Place> = ArrayList()
        if (results != null) {
            for (index in 0 until results.length()) {
                val candidate = results.optJSONObject(index)
                if (candidate != null && candidate.has("latitude") && candidate.has("longitude")) {
                    places.add(Place.fromSearch(candidate))
                }
            }
        }
        return places
    }

    @kotlin.Throws(IOException::class, JSONException::class)
    fun forecast(place: Place?): JSONObject {
        return get(
            coordinates(FORECAST, place)
                .appendQueryParameter("timezone", "auto")
                .appendQueryParameter("forecast_days", "10")
                .appendQueryParameter(
                    "current", "temperature_2m,relative_humidity_2m,apparent_temperature,"
                            + "is_day,weather_code,pressure_msl,wind_speed_10m,wind_direction_10m,"
                            + "wind_gusts_10m,visibility,uv_index"
                )
                .appendQueryParameter(
                    "hourly",
                    "temperature_2m,precipitation_probability,weather_code,is_day"
                )
                .appendQueryParameter(
                    "daily", "weather_code,temperature_2m_max,temperature_2m_min,"
                            + "sunrise,sunset,uv_index_max,precipitation_sum,precipitation_probability_max"
                )
                .build()
        )
    }

    @kotlin.Throws(IOException::class, JSONException::class)
    fun airQuality(place: Place?): Int {
        val current = get(
            coordinates(AIR_QUALITY, place)
                .appendQueryParameter("current", "us_aqi")
                .build()
        ).optJSONObject("current")
        return current?.optInt("us_aqi", -1) ?: -1
    }

    @kotlin.Throws(IOException::class, JSONException::class)
    private fun get(uri: Uri): JSONObject {
        val connection = URL(uri.toString()).openConnection() as HttpURLConnection
        connection.connectTimeout = 7000
        connection.readTimeout = 8000
        connection.instanceFollowRedirects = false
        connection.setRequestProperty("Accept", "application/json")
        try {
            val status = connection.responseCode
            if (status < 200 || status >= 300) {
                throw IOException("Weather service returned HTTP $status")
            }
            connection.inputStream.use { input ->
                ByteArrayOutputStream().use { output ->
                    val buffer = ByteArray(4096)
                    var length: Int
                    while ((input.read(buffer).also { length = it }) != -1) {
                        if (output.size() + length > MAX_RESPONSE_BYTES) {
                            throw IOException("Weather response exceeded the size limit")
                        }
                        output.write(buffer, 0, length)
                    }
                    return JSONObject(String(output.toByteArray(), StandardCharsets.UTF_8))
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val FORECAST = "https://api.open-meteo.com/v1/forecast"
        private const val GEOCODING = "https://geocoding-api.open-meteo.com/v1/search"
        private const val AIR_QUALITY = "https://air-quality-api.open-meteo.com/v1/air-quality"
        private const val MAX_RESPONSE_BYTES = 1048576

        private fun coordinates(endpoint: String, place: Place?): Uri.Builder {
            return Uri.parse(endpoint).buildUpon()
                .appendQueryParameter("latitude", place!!.latitude.toString())
                .appendQueryParameter("longitude", place.longitude.toString())
        }
    }
}
