package app.partlykelvin.weather

import android.os.Handler
import android.os.SystemClock
import app.partlykelvin.weather.HomeScreen.CityCard
import java.util.concurrent.ExecutorService
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

internal class SavedCitiesSession(
    private val store: WeatherStore, private val client: WeatherClient, private val main: Handler,
    private val worker: ExecutorService, private val changed: Runnable
) {
    private var retryAfter: Long = 0
    private var loading: Boolean = false
    private var status: String? = null
    private var closed: Boolean = false
    private var active: Future<*>? = null

    fun loading(): Boolean {
        return loading
    }

    fun status(): String? {
        return status
    }

    fun cards(): List<CityCard?> {
        var now: Long = System.currentTimeMillis()
        var cards: MutableList<CityCard?> = ArrayList<CityCard?>()
        for (place: Place? in store.favorites()) {
            var current: CityWeather? = store.overview(place)
            cards.add(
                CityCard(
                    place, current,
                    current != null && !current.isFresh(now, FRESHNESS)
                )
            )
        }
        return cards
    }

    fun refresh(force: Boolean) {
        if (closed || loading || (!force && SystemClock.elapsedRealtime() < retryAfter)) {
            return
        }

        var now: Long = System.currentTimeMillis()
        // Normal refreshes request only stale or missing readings. The Refresh button requests every saved city.
        var requests: MutableList<Place?> = ArrayList<Place?>()
        for (place: Place? in store.favorites()) {
            var preview: CityWeather? = store.overview(place)
            if (force || (preview == null) || !preview.isFresh(now, FRESHNESS)) {
                requests.add(place)
            }
        }
        if (requests.isEmpty()) {
            if (status != null) {
                status = null
                changed.run()
            }
            return
        }

        loading = true
        status = null
        changed.run()
        active = worker.submit(Runnable({
            try {
                var replies: Map<String, CityWeather>? = client.overview(requests)
                main.post(Runnable({ complete(replies, replies!!.size != requests.size) }))
            } catch (exception: Exception) {
                main.post(Runnable({ complete(null, true) }))
            }
        }))
    }

    private fun complete(replies: Map<String, CityWeather>?, incomplete: Boolean) {
        if (closed) {
            return
        }
        if (replies != null) {
            store.saveOverviews(replies)
        }
        loading = false
        // Give the provider time after a failed request. A manual refresh can retry immediately.
        retryAfter = if (incomplete) SystemClock.elapsedRealtime() + RETRY_DELAY else 0
        status = if (incomplete) "Some cities couldn’t refresh. Tap Refresh to try again." else null
        changed.run()
    }

    fun close() {
        closed = true
        if (active != null) {
            active!!.cancel(true)
        }
    }

    companion object {
        private val FRESHNESS: Long = TimeUnit.MINUTES.toMillis(15)
        private val RETRY_DELAY: Long = TimeUnit.SECONDS.toMillis(45)
    }
}
