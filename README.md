# Kairos

<p align="center">
  <img src="assets/kairos-readme-icon.png" width="112" alt="Kairos app icon">
</p>

<p align="center">
  <a href="https://github.com/CatStack-pixe/Kairos/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/CatStack-pixe/Kairos/ci.yml?branch=main&amp;label=CI" alt="CI"></a>
  &nbsp;
  <a href="https://github.com/CatStack-pixe/Kairos/releases/latest"><img src="https://img.shields.io/github/v/release/CatStack-pixe/Kairos?display_name=tag" alt="Latest release"></a>
  &nbsp;
  <a href="https://github.com/CatStack-pixe/Kairos/blob/main/LICENSE"><img src="https://img.shields.io/github/license/CatStack-pixe/Kairos" alt="MIT License"></a>
</p>

Kairos is an offline-first birthday calendar for Android and iOS, built with Kotlin Multiplatform and Compose Multiplatform.

## Features

- Gregorian and Chinese lunar birthdays with configurable leap-month behavior.
- Monthly calendar, lunar date labels, birthday markers, and upcoming birthday list.
- People records with contact details, notes, custom fields, and circle membership.
- Local avatar files shown in birthday rows and calendar cells, with image data included in backups. A saved QQ avatar binding refreshes on app launch and every 24 hours while the app is running; paste a WeChat avatar URL from `qlogo.cn` or choose an image for a non-refreshing local avatar. QQ numbers are not used to look up WeChat profiles.
- Local reminders with configurable lead time, time, and notification privacy.
- Full-screen photo backgrounds with automatic color extraction, manual palettes, and system/light/dark modes.
- Local SQLite storage; no account or server required.

The package name and Android application ID are `com.infinity.kairos`.

## Installation

Download the signed Android APK from [GitHub Releases](https://github.com/CatStack-pixe/Kairos/releases/latest).
Official releases use the dedicated Kairos signing key. If you are moving from a debug build,
export a backup from **设置 → 数据备份** and confirm that the file was saved outside the app
before uninstalling the debug build. Install the signed APK and restore your backup. Later official
releases signed with the same key install as in-place updates.

## Appearance

In **设置 → 全屏背景**, pick a local image up to 32 MB. Kairos keeps a JPEG copy with
a maximum edge of 2,048 pixels. Backups include that copy, so treat exports as private.
**调整效果** controls card blur and opacity, photo brightness and saturation, zoom (50–300%), and
position. The photo stays clear while the cards, top bar, and bottom bar let it show through.
Zooming out fills empty space with a softened version of the same photo.

**从图片取色** adapts controls to the selected image. Turn it off to use presets or edit the
primary and accent colors with the picker or a six-digit HEX value. Manual colors are retained
while automatic colors are active.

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

The debug APK under `build/outputs/apk/debug/` is signed with Android's debug key.
`assembleRelease` produces an unsigned build artifact, which must be signed before installation.
Use the signed APK attached to GitHub Releases for normal installation and updates.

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
| `notify live` | 灵动岛 | Request a Live Update using the mode and duration from **设置 → 灵动岛预览**. |
| `notify cancel` | 撤销测试 | Remove only test notifications. |
| `help` | 帮助 | List the available commands. |
| `clear` | 清空日志 | Clear the in-memory log buffer. |

Choose a compact icon or a countdown and set the duration from 5 to 120 seconds (default 30).
Android 16 and later decide whether to promote a notification to a status chip. Older Android versions
show a regular countdown notification. The iOS framework supports local notification tests.
Dynamic Island presentation requires a Live Activity in a host app with a widget extension.

## Android Notification Surfaces

Kairos schedules standard Android event notifications and exposes `AndroidNotificationSurfaceAdapter` for public platform-specific styling. Whether a device OS promotes a notification into a capsule or floating surface is controlled by that OS. The standard notification remains the fallback.
