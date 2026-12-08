# Weather — installation

[Русский](INSTALL.md) · [Беларуская](INSTALL.be.md)

The app is not on Google Play: it is installed from an APK file. It needs Android 14 or newer.

## 1. Download

On the phone, open the page of the latest version:
**https://github.com/hutouski-aliaksei/weather-app/releases/latest**
and tap the `weather-….apk` file under "Assets". The file (about 18 MB) is saved to Downloads.

## 2. Install

1. Open the downloaded file (from the browser's notification or from Files → Downloads).
2. The phone asks whether apps may be installed from this source: tap "Settings", turn on "Allow from this source" and go back.
3. Tap "Install".
4. If Google Play Protect warns about an unknown app: "More details" → "Install anyway". The app collects no data and shows no ads; this step is needed only because it is not from Google Play.

## 3. First start

- **Location:** choose "Approximate" and "While using the app". The app needs neither precise nor background location. You can also decline and just search for your city.
- **Notifications:** allow them if you want "Rain soon", MeteoAlarm warnings, the morning forecast and the walk advice. Each one is switched on separately in the app's settings.

## 4. Widgets and tile

- **Widget:** long-press an empty spot on the home screen → "Widgets" → "Weather" → "Clean" or "Glass". Resize by dragging; long-press the widget → "Settings" (place, look, transparency).
- **Quick settings tile:** the app's Settings → Home screen → "Add tile to quick settings".

## 5. Keeping the widget and notifications on time

Phones save battery by putting apps to sleep for long periods. Let the app work in the background (it uses a fraction of a percent of battery a day):

- **Samsung:** Settings → Apps → Weather → Battery → "Unrestricted". Also check that Weather is not in Settings → Device care → Battery → "Background usage limits" → "Sleeping apps".
- **Xiaomi (HyperOS / MIUI):** Settings → Apps → Manage apps → Weather → "Battery saver" → "No restrictions", and turn on "Autostart" there too.
- **Motorola:** Settings → Apps → Weather → App battery usage → "Unrestricted".

Shortcut on any phone: the app offers it on the home screen ("Allow"), or Settings → "Battery optimization" → "Allow". On Xiaomi still turn on "Autostart" by hand.

## 6. Updates

Once a day the app checks for a new version. If there is one, the home screen shows "New version … is available" → "Download". Open the downloaded file and tap "Update": bookmarks and settings are kept. To check by hand: Settings → "Updates".

## Data

Forecast and search: Open-Meteo; air quality and pollen: CAMS; radar: RainViewer; map: OpenStreetMap; warnings: MeteoAlarm. The app sends these services only the coordinates of the place you want the forecast for (approximate, to about a kilometre, for "My location"), and once a day asks GitHub "what is the latest version". No accounts, no ads, no analytics.
