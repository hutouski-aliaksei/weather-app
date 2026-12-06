# WeatherApp

Android-приложение прогноза погоды для узкого круга пользователей (APK, без Google Play).
План работ — [PLAN.md](PLAN.md).

## Окружение

| Что | Версия |
|---|---|
| JDK | 17 (`JAVA_HOME`) |
| Android SDK | `%LOCALAPPDATA%\Android\Sdk`: platform `android-37.2`, build-tools `36.0.0`, platform-tools |
| Gradle | 9.9.3 (wrapper, контрольная сумма закреплена) |
| Android Gradle Plugin | 9.5.3 |
| Kotlin | 2.5.0 |
| Compose BOM | 2026.12.00 |
| minSdk / targetSdk / compileSdk | 34 / 36 / 37.2 |

Путь к SDK задаётся в `local.properties` (файл не коммитится):

```
sdk.dir=C\:\\Users\\<user>\\AppData\\Local\\Android\\Sdk
```

## Команды

Собрать debug-APK (`app\build\outputs\apk\debug\app-debug.apk`):

```powershell
.\scripts\build.ps1
```

Собрать, установить на подключённый телефон и запустить:

```powershell
.\scripts\install.ps1
```

Скриншот телефона в `screenshots\<имя>.png`:

```powershell
.\scripts\screenshot.ps1 -Name main
```

Debug-сборка ставится как отдельное приложение `dev.weatherapp.debug` и не мешает будущей release-версии.
