package app.partlykelvin.weather

import android.net.Uri
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.StringJoiner

internal class WeatherClient() {
    @kotlin.Throws(IOException::class, JSONException::class)
    fun search(query: String?): List<Place?> {
        var uri: Uri = Uri.parse(GEOCODING).buildUpon()
            .appendQueryParameter("name", query)
            .appendQueryParameter("count", "12")
            .appendQueryParameter("language", "en")
            .build()
        var results: JSONArray? = get(uri).optJSONArray("results")
        var places: MutableList<Place?> = ArrayList<Place?>()
        if (results != null) {
            for (index in 0 until results.length()) {
                var candidate: JSONObject? = results.optJSONObject(index)
                if ((candidate != null) && candidate.has("latitude") && candidate.has("longitude")) {
                    places.add(Place.fromSearch(candidate))
                }
            }
        }
        return places
    }

    @kotlin.Throws(IOException::class, JSONException::class)
    fun overview(places: List<Place?>): Map<String, CityWeather> {
        if (places.isEmpty()) {
            return emptyMap()
        }
        // Fetch only current conditions for the Home cards and reserve the ten-day payload for a city’s forecast.
        var latitudes: StringJoiner = StringJoiner(",")
        var longitudes: StringJoiner = StringJoiner(",")
        for (place: Place? in places) {
            latitudes.add(place!!.latitude.toString())
            longitudes.add(place.longitude.toString())
        }
        var uri: Uri = Uri.parse(FORECAST).buildUpon()
            .appendQueryParameter("latitude", latitudes.toString())
            .appendQueryParameter("longitude", longitudes.toString())
            .appendQueryParameter("current", "temperature_2m,weather_code,is_day")
            .build()
        var response: Any = request(uri)
        return CityWeather.fromBatch(response, places, System.currentTimeMillis())
    }

    @kotlin.Throws(IOException::class, JSONException::class)
    fun forecast(place: Place?): JSONObject {
        return get(
            coordinates(FORECAST, place)
                .appendQueryParameter("timezone", "auto")
                .appendQueryParameter("forecast_days", "10")
                .appendQueryParameter(
                    "current", (("temperature_2m,relative_humidity_2m,apparent_temperature,"
                            + "is_day,weather_code,pressure_msl,wind_speed_10m,wind_direction_10m,"
                            + "wind_gusts_10m,visibility,uv_index"))
                )
                .appendQueryParameter(
                    "hourly",
                    "temperature_2m,precipitation_probability,weather_code,is_day"
                )
                .appendQueryParameter(
                    "daily", ("weather_code,temperature_2m_max,temperature_2m_min,"
                            + "sunrise,sunset,uv_index_max,precipitation_sum,precipitation_probability_max")
                )
                .build()
        )
    }

    @kotlin.Throws(IOException::class, JSONException::class)
    fun airQuality(place: Place?): Int {
        var current: JSONObject? = get(
            coordinates(AIR_QUALITY, place)
                .appendQueryParameter("current", "us_aqi")
                .build()
        ).optJSONObject("current")
        return if (current == null) -1 else current.optInt("us_aqi", -1)
    }

    @kotlin.Throws(IOException::class, JSONException::class)
    private fun get(uri: Uri): JSONObject {
        return request(uri) as? JSONObject
            ?: throw JSONException("Expected one weather response")
    }

    @kotlin.Throws(IOException::class, JSONException::class)
    private fun request(uri: Uri): Any {
        var connection: HttpURLConnection =
            URL(uri.toString()).openConnection() as HttpURLConnection
        connection.setConnectTimeout(7000)
        connection.setReadTimeout(8000)
        connection.setInstanceFollowRedirects(false)
        connection.setRequestProperty("Accept", "application/json")
        try {
            var status: Int = connection.getResponseCode()
            if (status < 200 || status >= 300) {
                throw IOException("Weather service returned HTTP " + status)
            }
            connection.getInputStream().use({ input ->
                ByteArrayOutputStream().use({ output ->
                    val buffer = ByteArray(4096)
                    var length: Int
                    while ((input.read(buffer).also({ length = it })) != -1) {
                        if (output.size() + length > MAX_RESPONSE_BYTES) {
                            throw IOException("Weather response exceeded the size limit")
                        }
                        output.write(buffer, 0, length)
                    }
                    return JSONTokener(
                        String(
                            output.toByteArray(),
                            StandardCharsets.UTF_8
                        )
                    ).nextValue()
                })
            })
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private val FORECAST: String = "https://api.open-meteo.com/v1/forecast"
        private val GEOCODING: String = "https://geocoding-api.open-meteo.com/v1/search"
        private val AIR_QUALITY: String = "https://air-quality-api.open-meteo.com/v1/air-quality"
        private val MAX_RESPONSE_BYTES: Int = 1048576

        private fun coordinates(endpoint: String, place: Place?): Uri.Builder {
            return Uri.parse(endpoint).buildUpon()
                .appendQueryParameter("latitude", place!!.latitude.toString())
                .appendQueryParameter("longitude", place.longitude.toString())
        }
    }
}
