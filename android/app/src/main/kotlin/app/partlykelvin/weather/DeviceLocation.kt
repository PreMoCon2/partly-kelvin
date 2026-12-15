package app.partlykelvin.weather

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.TimeUnit
import java.util.function.Consumer

internal class DeviceLocation(context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var listener: LocationListener? = null
    private var timeout: Runnable? = null

    @SuppressLint("MissingPermission")
    fun find(onLocation: Consumer<in Place>, onUnavailable: Runnable) {
        cancel()
        val locationManager = manager
        if (locationManager == null) {
            onUnavailable.run()
            return
        }

        val providers = locationManager.getProviders(true)
        // Reuse a recent location fix when available and register for a short update only when needed.
        var recent: Location? = null
        for (provider in providers) {
            val previous = try {
                locationManager.getLastKnownLocation(provider)
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: SecurityException) {
                null
            }
            if (previous != null &&
                SystemClock.elapsedRealtimeNanos() - previous.elapsedRealtimeNanos <= MAX_FIX_AGE &&
                (recent == null || previous.elapsedRealtimeNanos > recent.elapsedRealtimeNanos)
            ) {
                recent = previous
            }
        }
        if (recent != null) {
            onLocation.accept(placeFor(recent))
            return
        }

        val activeListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                if (listener === this) {
                    cancel()
                    onLocation.accept(placeFor(location))
                }
            }

            override fun onProviderEnabled(provider: String) = Unit

            override fun onProviderDisabled(provider: String) = Unit

            @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
            override fun onStatusChanged(provider: String, status: Int, extras: Bundle?) = Unit
        }
        listener = activeListener
        var registered = false
        for (provider in listOf("fused", LocationManager.NETWORK_PROVIDER)) {
            if (provider !in providers) continue
            try {
                locationManager.requestLocationUpdates(provider, 0L, 0f, activeListener, Looper.getMainLooper())
                registered = true
            } catch (_: IllegalArgumentException) {
                // A provider can disappear between discovery and registration.
            } catch (_: SecurityException) {
                // Other providers may be available with approximate permission.
            }
        }
        if (!registered) {
            cancel()
            onUnavailable.run()
            return
        }
        val locationTimeout = Runnable {
            cancel()
            onUnavailable.run()
        }
        timeout = locationTimeout
        main.postDelayed(locationTimeout, 12_000L)
    }

    fun cancel() {
        timeout?.let(main::removeCallbacks)
        timeout = null
        listener?.let { manager?.removeUpdates(it) }
        listener = null
    }

    private companion object {
        val MAX_FIX_AGE = TimeUnit.MINUTES.toNanos(10)

        fun placeFor(location: Location): Place =
            Place.nearby(location.latitude, location.longitude)
    }
}
