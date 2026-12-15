package app.partlykelvin.weather

import android.os.Handler
import app.partlykelvin.weather.WeatherStore.Cached
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

internal class ForecastSession(
    private val client: WeatherClient, private val store: WeatherStore, private val main: Handler,
    private val worker: ExecutorService, private val changed: Runnable
) {
    private var place: Place? = null
    private var weather: Cached? = null
    private var loading: Boolean = false
    private var error: String? = null
    private var version: Int = 0
    private var active: Future<*>? = null

    fun place(): Place? {
        return place
    }

    fun weather(): Cached? {
        return weather
    }

    fun loading(): Boolean {
        return loading
    }

    fun error(): String? {
        return error
    }

    val isFresh: Boolean
        get() {
            if (weather == null) {
                return false
            }
            var age: Long = System.currentTimeMillis() - weather!!.loadedAt
            return age >= 0 && age < FRESHNESS
        }

    fun select(selected: Place?, force: Boolean) {
        var different: Boolean = place == null || !(selected!!.cacheKey() == place!!.cacheKey())
        if (different) {
            cancel()
            place = selected
            weather = store.cached(selected)
        }
        store.select(selected)
        if (force || !loading && !this.isFresh) {
            load(selected)
        } else {
            if (this.isFresh) {
                error = null
            }
            changed.run()
        }
    }

    fun refresh() {
        if (place != null && !loading) {
            load(place)
        }
    }

    fun cancel() {
        version++
        loading = false
        if (active != null) {
            active!!.cancel(true)
            active = null
        }
    }

    private fun load(selected: Place?) {
        cancel()
        // Use a request version so a slow reply from an earlier city cannot replace the active forecast.
        var request: Int = version
        loading = true
        error = null
        changed.run()
        active = worker.submit(Runnable requestWork@ {
            try {
                val payload = client.forecast(selected)
                var fresh: Forecast = Forecast.fromJson(payload)
                var loadedAt: Long = System.currentTimeMillis()
                if (Thread.currentThread().isInterrupted()) {
                    return@requestWork
                }
                store.save(selected, payload, loadedAt, -1)
                main.post(Runnable({ accept(request, Cached(fresh, loadedAt, -1)) }))
                // Display the main forecast first because air quality comes from a separate optional endpoint.
                loadAirQuality(request, selected, payload, fresh, loadedAt)
            } catch (exception: Exception) {
                main.post(Runnable({
                    if (request == version) {
                        loading = false
                        error = if (exception is IOException
                        ) "Check your connection and try again."
                        else "The weather service returned an incomplete forecast. Try again shortly."
                        changed.run()
                    }
                }))
            }
        })
    }

    private fun loadAirQuality(
        request: Int,
        selected: Place?,
        payload: JSONObject?,
        fresh: Forecast,
        loadedAt: Long
    ) {
        try {
            var quality: Int = client.airQuality(selected)
            if (quality >= 0 && !Thread.currentThread().isInterrupted()) {
                store.save(selected, payload, loadedAt, quality)
                main.post(Runnable({ accept(request, Cached(fresh, loadedAt, quality)) }))
            }
        } catch (ignored: Exception) {
            // A separate air-quality failure leaves the forecast usable.
        }
    }

    private fun accept(request: Int, result: Cached) {
        if (request == version) {
            weather = result
            loading = false
            error = null
            changed.run()
        }
    }

    companion object {
        private val FRESHNESS: Long = TimeUnit.MINUTES.toMillis(15)
    }
}
