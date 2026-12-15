package app.partlykelvin.weather

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MenuItem
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.PopupMenu
import android.widget.Toast
import app.partlykelvin.weather.HomeScreen.Actions
import app.partlykelvin.weather.WeatherStore.Cached
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())
    private val weatherWorkers: ExecutorService = Executors.newFixedThreadPool(2)
    private val searchWorker: ExecutorService = Executors.newSingleThreadExecutor()
    private val client = WeatherClient()

    private lateinit var ui: Ui
    private var root: FrameLayout? = null
    private var store: WeatherStore? = null
    private var location: DeviceLocation? = null
    private lateinit var unit: TemperatureUnit
    private var place: Place? = null
    private var weather: Cached? = null
    private var home: HomeScreen? = null
    private var search: PlaceSearch? = null

    private var starting = true
    private var loading = false
    private var locating = false
    private var forecastError: String? = null
    private var locationMessage: String? = null
    private var forecastVersion = 0
    private var scrollY = 0
    private var activeForecast: Future<*>? = null

    public override fun onCreate(state: Bundle?) {
        setTheme(R.style.Theme_PartlyKelvin)
        super.onCreate(state)
        ui = Ui(this)
        store = WeatherStore(this)
        location = DeviceLocation(this)
        unit = store!!.unit()
        root = FrameLayout(this)
        root!!.setBackgroundColor(Ui.ICE)
        configureInsets()
        setContentView(root)
        if (state == null) {
            root!!.addView(BrandSplash(this, ui))
            main.postDelayed({ this.finishLaunch() }, 480)
        } else {
            finishLaunch()
        }
    }

    private fun configureInsets() {
        if (Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            val controller = window.insetsController
            if (controller != null) {
                val lightBars = (WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
                controller.setSystemBarsAppearance(lightBars, lightBars)
            }
            root!!.setOnApplyWindowInsetsListener { view: View, insets: WindowInsets ->
                val bars = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
                val ime = insets.getInsets(WindowInsets.Type.ime())
                view.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
                insets
            }
        } else {
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
    }

    private fun finishLaunch() {
        starting = false
        val saved = store!!.lastPlace()
        if (saved == null) {
            renderHome()
        } else {
            select(saved, false, false)
            if (saved.isDevice) {
                findLocation(false, false)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!starting && place != null && !loading && !locating && weather != null && !isFresh) {
            if (place!!.isDevice && checkSelfPermission(LOCATION_PERMISSION) == PackageManager.PERMISSION_GRANTED) {
                findLocation(false, false)
            } else {
                loadForecast(place)
            }
        }
    }

    private fun renderHome() {
        if (starting || search != null || isDestroyed) {
            return
        }
        if (home != null) {
            scrollY = home!!.scrollY
        }
        root!!.removeAllViews()
        val starred = place != null && store!!.isFavorite(place!!)
        val state = HomeScreen.State(
            place, weather, unit, starred, locating,
            loading, locationMessage, forecastError
        )
        val actions = Actions(
            { this.openSearch() },
            { findLocation(true, true) }, { this.refresh() }, { this.toggleFavorite() },
            { anchor: View -> this.showUnits(anchor) }, { this.showCredits() })
        home = HomeScreen(ui, state, actions)
        root!!.addView(home, FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH))
        val visible = home!!
        val restore = scrollY
        visible.post { visible.scrollTo(0, restore) }
    }

    private fun openSearch() {
        if (search != null) {
            return
        }
        if (home != null) {
            scrollY = home!!.scrollY
            home = null
        }
        root!!.removeAllViews()
        search = PlaceSearch(ui, store, client, searchWorker, { selected: Place? ->
            dismissSearch()
            select(selected, false, true)
        }, { this.closeSearch() }, {
            closeSearch()
            findLocation(true, true)
        })
        val width = resources.configuration.screenWidthDp
        root!!.addView(
            search, FrameLayout.LayoutParams(
                if (width > 645) ui.dp(645f) else Ui.MATCH,
                Ui.MATCH, Gravity.CENTER_HORIZONTAL
            )
        )
    }

    private fun closeSearch() {
        dismissSearch()
        renderHome()
    }

    private fun dismissSearch() {
        if (search != null) {
            search!!.close()
            search = null
        }
    }

    private fun toggleFavorite() {
        if (place != null && !place!!.isDevice) {
            val saved = store!!.toggleFavorite(place!!)
            Toast.makeText(this, if (saved) "Place saved" else "Place removed", Toast.LENGTH_SHORT)
                .show()
            renderHome()
        }
    }

    private fun showUnits(anchor: View) {
        val popup = PopupMenu(this, anchor)
        val units: Array<TemperatureUnit> = TemperatureUnit.entries.toTypedArray()
        for (index in units.indices) {
            val option = units[index]
            popup.menu.add(1, index, index, option.title + " (" + option.symbol + ")")
                .setCheckable(true).setChecked(unit == option)
        }
        popup.menu.setGroupCheckable(1, true, true)
        popup.setOnMenuItemClickListener { item: MenuItem ->
            unit = units[item.itemId]
            store!!.saveUnit(unit)
            renderHome()
            true
        }
        popup.show()
    }

    private fun showCredits() {
        AlertDialog.Builder(this)
            .setTitle("Weather data sources")
            .setItems(
                arrayOf(
                    "Forecasts · Open-Meteo", "Place search · GeoNames",
                    "Air quality · CAMS and Open-Meteo"
                )
            ) { dialog: DialogInterface?, choice: Int ->
                val links = arrayOf(
                    "https://open-meteo.com/", "https://www.geonames.org/",
                    "https://open-meteo.com/en/docs/air-quality-api"
                )
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(links[choice])))
                } catch (exception: ActivityNotFoundException) {
                    Toast.makeText(this, links[choice], Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun select(selected: Place?, force: Boolean, resetScroll: Boolean) {
        location!!.cancel()
        locating = false
        locationMessage = null
        forecastError = null
        if (resetScroll) {
            home = null
            scrollY = 0
        }
        val changed = place == null || selected!!.cacheKey() != place!!.cacheKey()
        place = selected
        store!!.select(selected)
        if (changed) {
            weather = store!!.cached(selected)
        }
        if (!changed && loading && !force) {
            renderHome()
        } else if (!force && isFresh) {
            if (changed) {
                cancelForecast()
            }
            renderHome()
        } else {
            loadForecast(selected)
        }
    }

    private val isFresh: Boolean
        get() = weather != null && System.currentTimeMillis() - weather!!.loadedAt < FORECAST_FRESHNESS

    private fun refresh() {
        if (place == null || loading) {
            return
        }
        if (place!!.isDevice) {
            if (checkSelfPermission(LOCATION_PERMISSION) == PackageManager.PERMISSION_GRANTED) {
                findLocation(true, true)
            } else {
                loadForecast(place)
            }
        } else {
            loadForecast(place)
        }
    }

    private fun loadForecast(selected: Place?) {
        cancelForecast()
        val request = forecastVersion
        loading = true
        forecastError = null
        renderHome()
        activeForecast = weatherWorkers.submit {
            try {
                val payload = client.forecast(selected)
                val fresh: Forecast = Forecast.fromJson(payload)
                val loadedAt = System.currentTimeMillis()
                if (Thread.currentThread().isInterrupted) {
                    return@submit
                }
                store!!.save(selected, payload, loadedAt, -1)
                main.post { showForecast(request, Cached(fresh, loadedAt, -1)) }
                loadAirQuality(request, selected, payload, fresh, loadedAt)
            } catch (exception: Exception) {
                main.post {
                    if (request == forecastVersion) {
                        loading = false
                        forecastError = if (exception is IOException
                        ) "Check your connection and try again."
                        else "The weather service returned an incomplete forecast. Try again shortly."
                        renderHome()
                    }
                }
            }
        }
    }

    private fun loadAirQuality(
        request: Int,
        selected: Place?,
        payload: JSONObject?,
        fresh: Forecast,
        loadedAt: Long
    ) {
        try {
            val quality = client.airQuality(selected)
            if (quality >= 0 && !Thread.currentThread().isInterrupted) {
                store!!.save(selected, payload, loadedAt, quality)
                main.post { showForecast(request, Cached(fresh, loadedAt, quality)) }
            }
        } catch (ignored: Exception) {
            // The forecast remains available when the air-quality endpoint is down.
        }
    }

    private fun showForecast(request: Int, result: Cached) {
        if (request == forecastVersion) {
            weather = result
            loading = false
            forecastError = null
            renderHome()
        }
    }

    private fun cancelForecast() {
        forecastVersion++
        loading = false
        if (activeForecast != null) {
            activeForecast!!.cancel(true)
        }
    }

    private fun findLocation(ask: Boolean, force: Boolean) {
        if (locating) {
            return
        }
        if (checkSelfPermission(LOCATION_PERMISSION) != PackageManager.PERMISSION_GRANTED) {
            if (ask) {
                requestPermissions(arrayOf(LOCATION_PERMISSION), LOCATION_REQUEST)
            }
            return
        }
        locating = true
        locationMessage = null
        renderHome()
        location!!.find({ result: Place? -> select(result, force, force) }, {
            locating = false
            if (force) {
                locationMessage =
                    "Location is unavailable. Check location settings or search for a city."
            }
            if (place != null && place!!.isDevice && force) {
                loadForecast(place)
            } else {
                renderHome()
            }
        })
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grants: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grants)
        if (requestCode == LOCATION_REQUEST) {
            if (grants.size > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) {
                findLocation(false, true)
            } else {
                locationMessage = "Search for a city to see its forecast."
                renderHome()
            }
        }
    }

    override fun onBackPressed() {
        if (search != null) {
            closeSearch()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        dismissSearch()
        cancelForecast()
        location!!.cancel()
        main.removeCallbacksAndMessages(null)
        searchWorker.shutdownNow()
        weatherWorkers.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val LOCATION_PERMISSION = Manifest.permission.ACCESS_COARSE_LOCATION
        private val FORECAST_FRESHNESS = TimeUnit.MINUTES.toMillis(15)
        private const val LOCATION_REQUEST = 42
    }
}
