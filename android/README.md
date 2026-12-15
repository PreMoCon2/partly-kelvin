# Partly Kelvin

A native Android weather app written in Kotlin that defaults to Kelvin. Search for a place or use your phone's approximate location. Star cities in their forecasts to add them to the Home overview. Tap a saved city to open its forecast, then use Home or Android Back to return. Open Settings from the gear on Home to choose Light or Dark, change temperature units, or view About.

## Run on your phone

1. Open this `android` folder in Android Studio.
2. Use JDK 17 for Gradle and make sure Android SDK 35 and Build Tools 34.0.0 are installed.
3. Let Gradle sync, enable USB debugging on your Android phone, and connect it.
4. Choose your phone in the device menu and run the `app` configuration.

The project also builds with `gradlew.bat assembleDebug` on Windows or `./gradlew assembleDebug` on macOS and Linux. It runs on Android 8.0 and later. The app uses Kotlin, Android platform views, and Android APIs.

## Forecast and location data

Forecasts and air quality come from [Open-Meteo](https://open-meteo.com/). The public endpoints are free for noncommercial use and require no API key. Search data is from [GeoNames](https://www.geonames.org/) and air quality is modeled by [CAMS](https://atmosphere.copernicus.eu/). Forecasts are model estimates. Local conditions can differ.

Location permission is optional. The app requests approximate location when you tap **Use my location**. Forecast coordinates and search terms go to Open-Meteo. The app saves your unit preference, recent and starred places, and a small forecast cache on the device.
