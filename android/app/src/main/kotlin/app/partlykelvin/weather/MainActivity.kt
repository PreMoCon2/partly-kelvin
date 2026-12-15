package app.partlykelvin.weather

import android.Manifest
import android.app.Activity
import android.app.UiModeManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PackageManager.NameNotFoundException
import android.graphics.Insets
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MenuItem
import android.view.View
import android.view.View.OnApplyWindowInsetsListener
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.Toast
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.function.Consumer

class MainActivity : Activity() {
    private enum class Page {
        HOME, FORECAST, SETTINGS, ABOUT
    }

    private val main: Handler = Handler(Looper.getMainLooper())
    private val weatherWorkers: ExecutorService = Executors.newFixedThreadPool(3)
    private val searchWorker: ExecutorService = Executors.newSingleThreadExecutor()
    private val client: WeatherClient = WeatherClient()

    private lateinit var ui: Ui
    private var root: FrameLayout? = null
    private var store: WeatherStore? = null
    private var location: DeviceLocation? = null
    private var appearance: Appearance? = null
    private lateinit var unit: TemperatureUnit
    private var forecast: ForecastSession? = null
    private var savedCities: SavedCitiesSession? = null

    private var page: Page = Page.HOME
    private var aboutParent: Page = Page.SETTINGS
    private var content: ScrollView? = null
    private var search: PlaceSearch? = null
    private var starting: Boolean = true
    private var locating: Boolean = false
    private var locationMessage: String? = null
    private var homeScroll: Int = 0
    private var cityScroll: Int = 0
    private var forecastScroll: Int = 0

    public override fun onCreate(state: Bundle?) {
        store = WeatherStore(this)
        appearance = store!!.appearance()
        setTheme(if (appearance!!.isDark) R.style.Theme_PartlyKelvin_Dark else R.style.Theme_PartlyKelvin)
        super.onCreate(state)
        applyLaunchTheme()
        ui = Ui(this, appearance)
        unit = store!!.unit()
        location = DeviceLocation(this)
        forecast = ForecastSession(
            client,
            store!!,
            main,
            weatherWorkers,
            Runnable({ update(Page.FORECAST) })
        )
        savedCities = SavedCitiesSession(
            store!!,
            client,
            main,
            weatherWorkers,
            Runnable({ update(Page.HOME) })
        )

        root = FrameLayout(this)
        root!!.setBackgroundColor(ui.background)
        configureInsets()
        setContentView(root)

        // A fresh launch opens Home. Android-driven recreation restores the page and scroll positions.
        if (state == null) {
            root!!.addView(BrandSplash(this, ui))
            main.postDelayed(Runnable({
                starting = false
                showHome()
            }), 480)
        } else {
            starting = false
            page = Page.valueOf(state.getString(DESTINATION, Page.HOME.name))
            aboutParent = Page.valueOf(state.getString(ABOUT_PARENT, Page.SETTINGS.name))
            homeScroll = state.getInt("home_scroll")
            cityScroll = state.getInt("city_scroll")
            forecastScroll = state.getInt("forecast_scroll")
            restorePage()
        }
    }

    private fun restorePage() {
        if (page == Page.FORECAST || (page == Page.ABOUT && aboutParent == Page.FORECAST)) {
            var last: Place? = store!!.lastPlace()
            if (last != null) {
                forecast!!.select(last, false)
            } else if (page == Page.FORECAST) {
                page = Page.HOME
            } else {
                aboutParent = Page.HOME
            }
        }
        render()
    }

    private fun applyLaunchTheme() {
        // Tell Android the app’s theme so the system launch screen can use the same palette.
        if (Build.VERSION.SDK_INT >= 31) {
            var manager: UiModeManager? = getSystemService<UiModeManager>(UiModeManager::class.java)
            if (manager != null) {
                manager.setApplicationNightMode(
                    if (appearance!!.isDark
                    ) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO
                )
            }
        }
    }

    private fun configureInsets() {
        if (Build.VERSION.SDK_INT >= 29) {
            getWindow().setNavigationBarContrastEnforced(false)
        }
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false)
            var controller: WindowInsetsController? = getWindow().getInsetsController()
            if (controller != null) {
                var lightBars: Int = (WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS)
                controller.setSystemBarsAppearance(
                    if (appearance!!.isDark) 0 else lightBars,
                    lightBars
                )
            }
            root!!.setOnApplyWindowInsetsListener(OnApplyWindowInsetsListener({ view: View, insets: WindowInsets ->
                var bars: Insets = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
                var ime: Insets = insets.getInsets(WindowInsets.Type.ime())
                view.setPadding(bars.left, bars.top, bars.right, maxOf(bars.bottom, ime.bottom))
                insets
            }))
        } else {
            var lightBars: Int =
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            getWindow().getDecorView()
                .setSystemUiVisibility(if (appearance!!.isDark) 0 else lightBars)
        }
    }

    protected override fun onResume() {
        super.onResume()
        if (starting || search != null) {
            return
        }
        if (page == Page.HOME) {
            savedCities!!.refresh(false)
        } else if (((page == Page.FORECAST) && (forecast!!.place() != null) && !forecast!!.loading()
                    && (forecast!!.weather() != null) && !forecast!!.isFresh && !locating)
        ) {
            if (forecast!!.place()!!.isDevice && hasLocationPermission()) {
                findLocation(false, false)
            } else {
                forecast!!.refresh()
            }
        }
    }

    private fun update(affected: Page) {
        if ((page == affected) && (search == null) && !isDestroyed()) {
            render()
        }
    }

    private fun render() {
        if (starting || (search != null) || isDestroyed()) {
            return
        }
        rememberScroll()
        root!!.removeAllViews()
        content = when (page) {
            Page.HOME -> homeView()
            Page.FORECAST -> forecastView()
            Page.SETTINGS -> SettingsScreen.create(ui,
                appearance,
                unit,
                Consumer<Appearance>({ next: Appearance -> this.chooseTheme(next) }),
                Consumer<View>({ anchor: View -> this.showUnits(anchor) }),
                Runnable({ this.showHome() }),
                Runnable({ showAbout(Page.SETTINGS) })
            )

            Page.ABOUT -> SettingsScreen.about(ui,
                versionName(),
                aboutBackLabel(),
                Runnable({ this.returnFromAbout() }),
                Consumer<String>({ url: String -> this.openSource(url) })
            )
        }
        root!!.addView(content, FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH))
        var current: ScrollView? = content
        var offset: Int = when (page) {
            Page.HOME -> homeScroll
            Page.FORECAST -> forecastScroll
            else -> 0
        }
        if (current is HomeScreen) {
            current.scrollCitiesTo(cityScroll)
        }
        current!!.post(Runnable({ current.scrollTo(0, offset) }))
    }

    private fun homeView(): HomeScreen {
        var state: HomeScreen.State = HomeScreen.State(
            savedCities!!.cards(), unit, locating,
            savedCities!!.loading(), savedCities!!.status(), locationMessage
        )
        var actions: HomeScreen.Actions = HomeScreen.Actions(Runnable({ this.showSettings() }),
            Runnable({ openSearch(true) }),
            Runnable({ openSearch(false) }),
            Runnable({ findLocation(true, true) }),
            Runnable({ savedCities!!.refresh(true) }),
            Runnable({ showAbout(Page.HOME) }),
            Consumer<Place?>({ city: Place? -> openForecast(city, false, true) })
        )
        return HomeScreen(ui, state, actions)
    }

    private fun forecastView(): ForecastScreen {
        var place: Place? = forecast!!.place()
        var state: ForecastScreen.State = ForecastScreen.State(
            place,
            forecast!!.weather(),
            unit,
            store!!.isFavorite(place),
            locating,
            forecast!!.loading(),
            locationMessage,
            forecast!!.error()
        )
        var actions: ForecastScreen.Actions = ForecastScreen.Actions(Runnable({ this.showHome() }),
            Runnable({ openSearch(true) }),
            Runnable({ findLocation(true, true) }),
            Runnable({ this.refreshForecast() }),
            Runnable({ this.toggleFavorite() }),
            Consumer<View>({ anchor: View -> this.showUnits(anchor) }),
            Runnable({ showAbout(Page.FORECAST) })
        )
        return ForecastScreen(ui, state, actions)
    }

    // Keep the overview and forecast scroll positions separate when either screen is rebuilt.
    private fun rememberScroll() {
        when (val current = content) {
            is HomeScreen -> {
                homeScroll = current.scrollY
                cityScroll = current.citiesScrollX()
            }
            is ForecastScreen -> forecastScroll = current.scrollY
        }
    }

    private fun showHome() {
        dismissSearch()
        // Stop pending detail and location work before returning to the saved-city overview.
        location!!.cancel()
        locating = false
        locationMessage = null
        forecast!!.cancel()
        page = Page.HOME
        render()
        savedCities!!.refresh(false)
    }

    private fun showSettings() {
        location!!.cancel()
        locating = false
        page = Page.SETTINGS
        render()
    }

    private fun openForecast(city: Place?, force: Boolean, resetScroll: Boolean) {
        dismissSearch()
        location!!.cancel()
        locating = false
        locationMessage = null
        if (resetScroll) {
            rememberScroll()
            content = null
            forecastScroll = 0
        }
        page = Page.FORECAST
        forecast!!.select(city, force)
    }

    private fun chooseTheme(next: Appearance) {
        if (next != appearance) {
            store!!.saveAppearance(next)
            recreate()
        }
    }

    private fun showAbout(parent: Page) {
        location!!.cancel()
        locating = false
        aboutParent = parent
        page = Page.ABOUT
        render()
    }

    private fun aboutBackLabel(): String {
        return when (aboutParent) {
            Page.FORECAST -> "Forecast"
            Page.SETTINGS -> "Settings"
            else -> "Home"
        }
    }

    private fun returnFromAbout() {
        if (aboutParent == Page.HOME || (aboutParent == Page.FORECAST && forecast!!.place() == null)) {
            showHome()
        } else {
            page = aboutParent
            render()
        }
    }

    private fun openSearch(focusSearch: Boolean) {
        if (search != null) {
            return
        }
        location!!.cancel()
        locating = false
        rememberScroll()
        content = null
        root!!.removeAllViews()
        search = PlaceSearch(ui, store, client, searchWorker,
            Consumer<Place?>({ selected: Place? -> openForecast(selected, false, true) }),
            Runnable({ this.closeSearch() }), Runnable({
                closeSearch()
                findLocation(true, true)
            }), focusSearch
        )
        var width: Int = getResources().getConfiguration().screenWidthDp
        root!!.addView(
            search, FrameLayout.LayoutParams(
                if (width > 645) ui.dp(645f) else Ui.MATCH,
                Ui.MATCH, Gravity.CENTER_HORIZONTAL
            )
        )
    }

    private fun closeSearch() {
        dismissSearch()
        render()
    }

    private fun dismissSearch() {
        if (search != null) {
            search!!.close()
            search = null
        }
    }

    private fun toggleFavorite() {
        var place: Place? = forecast!!.place()
        if (place != null && !place.isDevice) {
            var saved: Boolean = store!!.toggleFavorite(place)
            Toast.makeText(this, if (saved) "City saved" else "City removed", Toast.LENGTH_SHORT)
                .show()
            render()
        }
    }

    private fun showUnits(anchor: View) {
        var popup: PopupMenu = PopupMenu(this, anchor)
        var units: Array<TemperatureUnit> = TemperatureUnit.entries.toTypedArray()
        for (index in units.indices) {
            var option: TemperatureUnit = units.get(index)
            popup.getMenu().add(1, index, index, option.title + " (" + option.symbol + ")")
                .setCheckable(true).setChecked(unit == option)
        }
        popup.getMenu().setGroupCheckable(1, true, true)
        popup.setOnMenuItemClickListener(PopupMenu.OnMenuItemClickListener({ item: MenuItem ->
            unit = units.get(item.getItemId())
            store!!.saveUnit(unit)
            render()
            true
        }))
        popup.show()
    }

    private fun versionName(): String? {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName
        } catch (exception: NameNotFoundException) {
            return ""
        }
    }

    private fun openSource(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (exception: ActivityNotFoundException) {
            Toast.makeText(this, url, Toast.LENGTH_LONG).show()
        }
    }

    private fun refreshForecast() {
        var place: Place? = forecast!!.place()
        if (place != null && !forecast!!.loading()) {
            if (place.isDevice && hasLocationPermission()) {
                findLocation(true, true)
            } else {
                forecast!!.refresh()
            }
        }
    }

    private fun hasLocationPermission(): Boolean {
        return checkSelfPermission(LOCATION_PERMISSION) == PackageManager.PERMISSION_GRANTED
    }

    private fun findLocation(ask: Boolean, force: Boolean) {
        if (locating) {
            return
        }
        if (!hasLocationPermission()) {
            if (ask) {
                requestPermissions(arrayOf<String>(LOCATION_PERMISSION), LOCATION_REQUEST)
            }
            return
        }
        locating = true
        locationMessage = null
        render()
        location!!.find(Consumer<Place?>({ result: Place? ->
            openForecast(
                result,
                force,
                page == Page.HOME
            )
        }), Runnable({
            locating = false
            if (force) {
                locationMessage =
                    "Location is unavailable. Check location settings or search for a city."
            }
            if (page == Page.FORECAST && forecast!!.place()!!.isDevice) {
                forecast!!.refresh()
            } else {
                render()
            }
        }))
    }

    public override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grants: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grants)
        if (requestCode == LOCATION_REQUEST) {
            if (grants.size > 0 && grants.get(0) == PackageManager.PERMISSION_GRANTED) {
                findLocation(false, true)
            } else {
                locationMessage = "Search for a city to see its forecast."
                render()
            }
        }
    }

    public override fun onBackPressed() {
        if (search != null) {
            closeSearch()
            return
        }
        when (page) {
            Page.HOME -> super.onBackPressed()
            Page.FORECAST, Page.SETTINGS -> showHome()
            Page.ABOUT -> returnFromAbout()
        }
    }

    protected override fun onSaveInstanceState(state: Bundle) {
        rememberScroll()
        state.putString(DESTINATION, page.name)
        state.putString(ABOUT_PARENT, aboutParent.name)
        state.putInt("home_scroll", homeScroll)
        state.putInt("city_scroll", cityScroll)
        state.putInt("forecast_scroll", forecastScroll)
        super.onSaveInstanceState(state)
    }

    protected override fun onDestroy() {
        dismissSearch()
        forecast!!.cancel()
        savedCities!!.close()
        location!!.cancel()
        main.removeCallbacksAndMessages(null)
        searchWorker.shutdownNow()
        weatherWorkers.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private val LOCATION_PERMISSION: String = Manifest.permission.ACCESS_COARSE_LOCATION
        private val LOCATION_REQUEST: Int = 42
        private val DESTINATION: String = "destination"
        private val ABOUT_PARENT: String = "about_parent"
    }
}
