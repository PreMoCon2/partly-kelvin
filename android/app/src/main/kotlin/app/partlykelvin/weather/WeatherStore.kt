package app.partlykelvin.weather

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import kotlin.Any
import kotlin.Boolean
import kotlin.Comparator
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.toString

internal class WeatherStore(context: Context) {
    internal data class Cached(val forecast: Forecast, val loadedAt: Long, val airQuality: Int)

    private val preferences: SharedPreferences =
        context.getSharedPreferences("weather_preferences", Context.MODE_PRIVATE)
    private val forecasts: SharedPreferences =
        context.getSharedPreferences("weather_cache", Context.MODE_PRIVATE)

    fun unit(): TemperatureUnit {
        return TemperatureUnit.restore(preferences.getString("temperature_unit", ""))
    }

    fun saveUnit(unit: TemperatureUnit?) {
        preferences.edit().putString("temperature_unit", unit!!.name).apply()
    }

    fun lastPlace(): Place? {
        return try {
            Place.fromJson(JSONObject(preferences.getString(LAST_PLACE, "").orEmpty()))
        } catch (exception: JSONException) {
            null
        }
    }

    fun select(place: Place?) {
        try {
            preferences.edit().putString(LAST_PLACE, place!!.toJson().toString()).apply()
        } catch (exception: JSONException) {
            return
        }
        if (!place.isDevice) {
            val recents = recents()
            recents.removeIf { previous: Place? -> place.id == previous!!.id }
            recents.add(0, place)
            savePlaces(RECENTS, recents, 6)
        }
    }

    fun recents(): MutableList<Place?> {
        return places(RECENTS)
    }

    fun favorites(): MutableList<Place?> {
        return places(FAVORITES)
    }

    fun isFavorite(place: Place): Boolean {
        return favorites().stream().anyMatch { saved: Place? -> saved!!.id == place.id }
    }

    fun toggleFavorite(place: Place): Boolean {
        val favorites = favorites()
        val removed = favorites.removeIf { saved: Place? -> saved!!.id == place.id }
        if (!removed) {
            favorites.add(0, place)
        }
        savePlaces(FAVORITES, favorites, 20)
        return !removed
    }

    fun cached(place: Place?): Cached? {
        try {
            val saved = JSONObject(forecasts.getString(CACHE_PREFIX + place!!.cacheKey(), "").orEmpty())
            return Cached(
                Forecast.fromJson(saved.getJSONObject("forecast")),
                saved.getLong("loadedAt"), saved.optInt("airQuality", -1)
            )
        } catch (exception: JSONException) {
            return null
        }
    }

    @kotlin.jvm.Synchronized
    fun save(place: Place?, payload: JSONObject?, loadedAt: Long, airQuality: Int) {
        val key = CACHE_PREFIX + place!!.cacheKey()
        if (loadedAt < cachedAt(forecasts.getString(key, ""))) {
            return
        }
        try {
            forecasts.edit().putString(
                key,
                JSONObject().put("forecast", payload).put("loadedAt", loadedAt)
                    .put("airQuality", airQuality).toString()
            ).apply()
            removeOldForecasts()
        } catch (ignored: JSONException) {
            // The weather remains available for this session if it cannot be cached.
        }
    }

    private fun removeOldForecasts() {
        val all = forecasts.all
        val cacheKeys: MutableList<String> = ArrayList()
        for (key in all.keys) {
            if (key.startsWith(CACHE_PREFIX)) {
                cacheKeys.add(key)
            }
        }
        cacheKeys.sortWith(Comparator<String> { left: String, right: String ->
            java.lang.Long.compare(
                cachedAt(
                    all[right]
                ), cachedAt(all[left])
            )
        })
        val editor = forecasts.edit()
        for (index in CACHE_LIMIT until cacheKeys.size) {
            editor.remove(cacheKeys[index])
        }
        editor.apply()
    }

    private fun places(key: String): MutableList<Place?> {
        val places: MutableList<Place?> = ArrayList()
        try {
            val saved = JSONArray(preferences.getString(key, "[]"))
            for (index in 0 until saved.length()) {
                val item = saved.optJSONObject(index)
                if (item != null) {
                    places.add(Place.fromJson(item))
                }
            }
        } catch (ignored: JSONException) {
            // A damaged entry should not prevent the app from opening.
        }
        return places
    }

    private fun savePlaces(key: String, places: List<Place?>, limit: Int) {
        val saved = JSONArray()
        for (index in 0 until minOf(places.size, limit)) {
            try {
                saved.put(places[index]!!.toJson())
            } catch (ignored: JSONException) {
                // Skip an invalid coordinate.
            }
        }
        preferences.edit().putString(key, saved.toString()).apply()
    }

    companion object {
        private const val CACHE_LIMIT = 6
        private const val CACHE_PREFIX = "forecast:"
        private const val LAST_PLACE = "last_place"
        private const val FAVORITES = "favorites"
        private const val RECENTS = "recents"

        private fun cachedAt(saved: Any?): Long {
            return try {
                JSONObject(saved.toString()).optLong("loadedAt")
            } catch (exception: JSONException) {
                0
            }
        }
    }
}
