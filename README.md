# WeatherApp

Android-приложение прогноза погоды для узкого круга пользователей (APK, без Google Play).
**Установить на телефон:** [инструкция](docs/INSTALL.md) · [Беларуская](docs/INSTALL.be.md) · [English](docs/INSTALL.en.md). Последняя версия — в [Releases](https://github.com/hutouski-aliaksei/weather-app/releases/latest).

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

## Выпуск новой версии

Приложение раз в сутки проверяет последний релиз на GitHub (`UPDATE_REPO` в `app/build.gradle.kts`) и, если версия новее установленной, показывает плашку «Доступна новая версия» со ссылкой на APK. Поэтому каждая версия выпускается релизом в этом репозитории.

1. В `app/build.gradle.kts` увеличить `versionCode` на 1 и поднять `versionName` (например, `1.0.0` → `1.0.1`).
2. Закоммитить все изменения в `main`.
3. Проверить без публикации, затем выпустить:

```powershell
.\scripts\release.ps1 -Notes "Что нового: …" -DryRun
.\scripts\release.ps1 -Notes "Что нового: …"
```

Скрипт прогоняет тесты, собирает release-APK, проверяет, что он подписан release-ключом, кладёт его в `dist\weather-<версия>.apk`, ставит тег `v<версия>`, отправляет `main` и тег на GitHub и создаёт релиз с APK (`gh` должен быть авторизован: `gh auth status`).

## Ключ подписи

Release-сборка подписывается ключом `C:\ClaudeCode\WeatherApp-keys\weatherapp-release.jks`; пароль и путь — в `keystore.properties` в корне проекта (оба файла не в git). **Ключ нельзя терять:** обновление ставится поверх старой версии, только если подписано тем же ключом; с новым ключом всем пришлось бы удалить приложение (вместе с закладками и настройками) и поставить заново.

Резервная копия: папка `WeatherApp-keys` целиком (`weatherapp-release.jks` и `keystore.properties`) — на флешку и/или в менеджер паролей. Отпечаток сертификата (SHA-256): `8c6b67ecd0775c388b31b89db68a5bf7248369f376d5f3bd87537bd102246526`.

На новом компьютере: положить `.jks` куда угодно, скопировать `keystore.properties` в корень проекта и поправить в нём `storeFile`.
