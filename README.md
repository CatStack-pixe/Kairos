# Kairos

Kairos is an offline-first birthday calendar for Android and iOS, built with Kotlin Multiplatform and Compose Multiplatform.

## Features

- Gregorian and Chinese lunar birthdays with configurable leap-month behavior.
- Monthly calendar, lunar date labels, birthday markers, and upcoming birthday list.
- People records with contact details, notes, custom fields, and circle membership.
- Local avatar files shown in birthday rows and calendar cells, with image data included in backups. A saved QQ avatar binding refreshes on app launch and every 24 hours while the app is running; paste a WeChat avatar URL from `qlogo.cn` or choose an image for a non-refreshing local avatar. QQ numbers are not used to look up WeChat profiles.
- Local reminders with configurable lead time, time, and notification privacy.
- Low-saturation theme presets, custom colors, and system/light/dark modes.
- Local SQLite storage; no account or server required.

The package name and Android application ID are `com.infinity.kairos`.

## Source Layout

- `src/commonMain`: domain models, calendar rules, persistence, and shared Compose UI.
- `src/commonTest`: shared calendar and reminder-planning tests.
- `src/androidMain`: Android app entry point, SQLite driver, and notifications.
- `src/iosMain`: iOS framework entry point, SQLite driver, and local notifications.

Feature packages depend on domain models and repository interfaces. Platform APIs stay in platform source sets.
File selection and backup documents use native platform pickers through FileKit.

## Build

Use JDK 21 and the Gradle wrapper.

The app version is managed in `version.properties`. Bump `versionCode` for each
release and update `versionName` when changing the release version. Gradle adds
the current Git short hash to Android's version name and APK filename. A dirty
worktree adds a `-dirty` suffix; builds without Git metadata use `nogit`.

```shell
gradlew.bat jvmTest
gradlew.bat assembleDebug
gradlew.bat printAppVersion
```

Android APKs are written under `build/outputs/apk/<variant>/` with names such
as `Kairos-v0.1.0-<short-hash>.apk`. The output directory identifies the
variant. Supply `-PgitHash=<hash>` when building from a source archive without
Git metadata.

Install the APK from `build/outputs/apk/debug/`; the debug variant is signed
with Android's debug key. The release variant is unsigned until release signing
credentials are configured, so it cannot be installed as-is. `gradlew build`
may produce both variants; do not select the APK under `release/` for local
installation.

The Android build requires Android SDK 36. On macOS with Xcode installed, build the iOS simulator framework with:

```shell
bash gradlew jvmTest linkDebugFrameworkIosSimulatorArm64
```

## Debug console

Open **调试** at the right end of the bottom bar to filter by level, copy the visible entries, or
clear the in-memory buffer. Levels are color-coded. Each line uses
`[timestamp][level][module] message`. The app keeps the latest 1,000 entries for
the current process; Android also writes them to Logcat under the `Kairos` tag.
Android startup logs the model, OS/API version, app version, and timezone.
Person form events record field names and validation/save steps, never entered
field values.

Tap a shortcut or type a command and press Send. The console accepts only built-in commands.

| Command | Shortcut | Action |
| --- | --- | --- |
| `notify status` | 通知状态 | Check the current notification settings. |
| `notify test` | 测试通知 | Post a local test notification. |
| `notify live` | 灵动岛 | Start a 30-second Android countdown and request Live Update promotion on Android 16 or later. |
| `notify cancel` | 撤销测试 | Remove only test notifications. |
| `help` | 帮助 | List the available commands. |
| `clear` | 清空日志 | Clear the in-memory log buffer. |

The Android system decides whether to promote a countdown to a status chip. Older Android versions
show a regular countdown notification. The iOS framework supports local notification tests.
Dynamic Island presentation requires a Live Activity in a host app with a widget extension.

## Android Notification Surfaces

Kairos schedules standard Android event notifications and exposes `AndroidNotificationSurfaceAdapter` for public platform-specific styling. Whether a device OS promotes a notification into a capsule or floating surface is controlled by that OS. The standard notification remains the fallback.
