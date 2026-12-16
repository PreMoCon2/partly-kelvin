<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/partly-kelvin-icon-dark.png">
    <source media="(prefers-color-scheme: light)" srcset="assets/partly-kelvin-icon-ice-blue.png">
    <img src="assets/partly-kelvin-icon-ice-blue.png" alt="Partly Kelvin thermometer K logo" width="144" height="144">
  </picture>
</p>

# Partly Kelvin

Partly Kelvin is a native Android weather app written in Kotlin. It answers the question nobody asked: what's the weather like in Kelvin? A comfortable 20 °C shows up as **293 K**. You can switch to Celsius or Fahrenheit any time.

## What you can see

| Screen | What it shows |
| --- | --- |
| Home | A swipeable row of saved cities with their current temperature and conditions, plus recent searches. |
| Forecast | Current conditions, feels-like temperature, the next 24 hours, and a 10-day forecast with highs and lows. Tap a day for more detail. |
| Weather details | Humidity, wind and gusts, precipitation, visibility, pressure, UV index, sunrise, sunset, and air quality when available. |
| Settings | Light and Dark themes, Kelvin/Celsius/Fahrenheit, and an About page with data credits. |

Search for a city or postal code, or tap **Use my location** for the forecast nearby. Tap the star in a forecast to add the city to Home. Open any saved city from its card and use **Home** or Android Back to return. The app keeps a small cache so recent forecasts are available when the connection drops.

## Run on an Android phone

1. Download or clone this repository. In Android Studio, open the [android](android/) folder, which contains `settings.gradle`.
2. Set the Gradle JDK to 17. Install Android SDK Platform 35 and SDK Build Tools 34.0.0 if Android Studio prompts for them, then let Gradle sync.
3. Connect a phone running Android 8.0 or newer with USB debugging enabled. Accept the debugging prompt on the phone, select the phone and the `app` run configuration, then click **Run**.

From the `android` folder, run `gradlew.bat assembleDebug` on Windows or `./gradlew assembleDebug` on macOS or Linux. The APK builds to `app/build/outputs/apk/debug/app-debug.apk`. Add `:app:lintDebug` to check the code and Android resources.

## Code and weather data

- [Kotlin app source](android/app/src/main/kotlin/app/partlykelvin/weather) contains the Activity, Home and forecast screens, Settings, forecast parsing, and the local cache. The UI uses Android platform views.
- [Android resources](android/app/src/main/res) contain the system launch icon, light and dark assets, themes, and app styles.
- [Open-Meteo](https://open-meteo.com/) provides forecasts and location search. The public endpoints require no API key and are free for noncommercial use under [Open-Meteo's terms](https://open-meteo.com/en/terms). Locations come from [GeoNames](https://www.geonames.org/), and air quality data is modeled by [CAMS](https://atmosphere.copernicus.eu/).

Approximate location is optional and requested when you tap **Use my location**. Open-Meteo receives search queries and the coordinates needed for a forecast. The app keeps your settings, saved and recent places, and cached readings on the device. See the [Android build notes](android/README.md) for more detail.

## Wallpapers

| | Desktop | Phone | App icon |
| --- | --- | --- | --- |
| Light | [Centered 4K](assets/partly-kelvin-desktop-4k-centered.png) | [Phone wallpaper](assets/partly-kelvin-phone-ice-blue.png) | [Light icon](assets/partly-kelvin-icon-ice-blue.png) |
| Dark | [Centered 4K](assets/partly-kelvin-desktop-4k-dark.png) · [1080p](assets/partly-kelvin-desktop-1080p-dark.png) | [Phone wallpaper](assets/partly-kelvin-phone-dark.png) | [Dark icon](assets/partly-kelvin-icon-dark.png) |

## Project history

- [v0.1.0](https://github.com/PreMoCon2/partly-kelvin/tree/v0.1.0) introduced the weather app, branded splash screen, search, forecasts, and temperature units.
- [v0.1.1](https://github.com/PreMoCon2/partly-kelvin/tree/v0.1.1) added more space around the thermometer K on Android's system launch screen.
- [v0.2.0](https://github.com/PreMoCon2/partly-kelvin/tree/v0.2.0) introduced the saved-city Home, Settings, and Dark mode.

See the [changelog](CHANGELOG.md) for the artwork milestones and source annotations.
