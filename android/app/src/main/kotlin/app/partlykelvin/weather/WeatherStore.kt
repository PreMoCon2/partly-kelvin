package app.partlykelvin.weather

import android.content.Context
import android.content.SharedPreferences
import android.content.SharedPreferences.Editor
import app.partlykelvin.weather.Forecast.Now
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.function.Predicate
import kotlin.Any
import kotlin.Boolean
import kotlin.Comparator
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.toString

internal class WeatherStore(context: Context) {
    internal data class Cached(val forecast: Forecast, val loadedAt: Long, val airQuality: Int)

    private val preferences: SharedPreferences
    private val forecasts: SharedPreferences

    init {
        preferences = context.getSharedPreferences("weather_preferences", Context.MODE_PRIVATE)
        forecasts = context.getSharedPreferences("weather_cache", Context.MODE_PRIVATE)
    }

    fun unit(): TemperatureUnit {
        return TemperatureUnit.restore(preferences.getString("temperature_unit", ""))
    }

    fun saveUnit(unit: TemperatureUnit?) {
        preferences.edit().putString("temperature_unit", unit!!.name).apply()
    }

    fun appearance(): Appearance {
        return Appearance.restore(preferences.getString("appearance", ""))
    }

    fun saveAppearance(appearance: Appearance) {
        preferences.edit().putString("appearance", appearance.name).apply()
    }

    fun lastPlace(): Place? {
        try {
            return Place.fromJson(JSONObject(preferences.getString(LAST_PLACE, "").orEmpty()))
        } catch (exception: JSONException) {
            return null
        }
    }

    fun select(place: Place?) {
        try {
            preferences.edit().putString(LAST_PLACE, place!!.toJson().toString()).apply()
        } catch (exception: JSONException) {
            return
        }
        if (!place.isDevice) {
            var recents: MutableList<Place?> = recents()
            recents.removeIf(Predicate<Place?>({ previous: Place? -> (place.id == previous!!.id) }))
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

    fun isFavorite(place: Place?): Boolean {
        return favorites().stream()
            .anyMatch(Predicate<Place?>({ saved: Place? -> (saved!!.id == place!!.id) }))
    }

    @kotlin.jvm.Synchronized
    fun toggleFavorite(place: Place): Boolean {
        var favorites: MutableList<Place?> = favorites()
        var removed: Boolean =
            favorites.removeIf(Predicate<Place?>({ saved: Place? -> (saved!!.id == place.id) }))
        if (!removed) {
            favorites.add(0, place)
        }
        savePlaces(FAVORITES, favorites, 20)
        if (removed) {
            forecasts.edit().remove("overview:" + place.id).apply()
        }
        return !removed
    }

    fun cached(place: Place?): Cached? {
        try {
            var saved: JSONObject =
                JSONObject(forecasts.getString(CACHE_PREFIX + place!!.cacheKey(), "").orEmpty())
            return Cached(
                Forecast.fromJson(saved.getJSONObject("forecast")),
                saved.getLong("loadedAt"), saved.optInt("airQuality", -1)
            )
        } catch (exception: JSONException) {
            return null
        }
    }

    fun overview(place: Place?): CityWeather? {
        var preview: CityWeather? =
            CityWeather.restore(forecasts.getString("overview:" + place!!.id, ""))
        var detail: Cached? = cached(place)
        // Prefer the newest reading, whether it came from the Home batch or a detailed forecast.
        if (detail != null && (preview == null || detail.loadedAt > preview.updatedAt)) {
            var now: Now = detail.forecast.now
            return CityWeather(now.temperature, now.code, now.daylight, detail.loadedAt)
        }
        return preview
    }

    @kotlin.jvm.Synchronized
    fun saveOverviews(overviews: Map<String, CityWeather>) {
        var editor: Editor = forecasts.edit()
        for (place: Place? in favorites()) {
            var current: CityWeather? = overviews.get(place!!.id)
            if (current == null) {
                continue
            }
            var key: String? = "overview:" + place.id
            var previous: CityWeather? = CityWeather.restore(forecasts.getString(key, ""))
            if (previous == null || current.updatedAt >= previous.updatedAt) {
                try {
                    editor.putString(key, current.toJson().toString())
                } catch (ignored: JSONException) {
                    // A partial provider reply can be retried without damaging a saved city.
                }
            }
        }
        editor.apply()
    }

    @kotlin.jvm.Synchronized
    fun save(place: Place?, payload: JSONObject?, loadedAt: Long, airQuality: Int) {
        var key: String? = CACHE_PREFIX + place!!.cacheKey()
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
        var all: Map<String, *> = forecasts.getAll()
        val cacheKeys = mutableListOf<String>()
        for (key: String in all.keys) {
            if (key.startsWith(CACHE_PREFIX)) {
                cacheKeys.add(key)
            }
        }
        cacheKeys.sortWith(Comparator<String>({ left: String, right: String ->
            java.lang.Long.compare(
                cachedAt(all.get(right)),
                cachedAt(all.get(left))
            )
        }))
        var editor: Editor = forecasts.edit()
        // Limit the larger forecast payloads separately from the compact saved-city readings.
        for (index in CACHE_LIMIT until cacheKeys.size) {
            editor.remove(cacheKeys.get(index))
        }
        editor.apply()
    }

    private fun places(key: String): MutableList<Place?> {
        var places: MutableList<Place?> = ArrayList<Place?>()
        try {
            var saved: JSONArray = JSONArray(preferences.getString(key, "[]").orEmpty())
            for (index in 0 until saved.length()) {
                var item: JSONObject? = saved.optJSONObject(index)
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
        var saved: JSONArray = JSONArray()
        for (index in 0 until minOf(places.size, limit)) {
            try {
                saved.put(places.get(index)!!.toJson())
            } catch (ignored: JSONException) {
                // Skip an invalid coordinate.
            }
        }
        preferences.edit().putString(key, saved.toString()).apply()
    }

    companion object {
        private val CACHE_LIMIT: Int = 6
        private val CACHE_PREFIX: String = "forecast:"
        private val LAST_PLACE: String = "last_place"
        private val FAVORITES: String = "favorites"
        private val RECENTS: String = "recents"

        private fun cachedAt(saved: Any?): Long {
            try {
                return JSONObject(saved.toString()).optLong("loadedAt")
            } catch (exception: JSONException) {
                return 0
            }
        }
    }
}
