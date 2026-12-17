<p align="center">
  <img src="assets/kairos-readme-icon.png" alt="Kairos" width="160">
</p>

<h1 align="center">Kairos</h1>

<p align="center">
  <a href="https://github.com/CatStack-pixe/Kairos/releases"><img src="https://img.shields.io/github/downloads/CatStack-pixe/Kairos/total?style=flat-square&amp;label=downloads" alt="Downloads"></a>
  <a href="https://github.com/CatStack-pixe/Kairos/releases/latest"><img src="https://img.shields.io/github/v/release/CatStack-pixe/Kairos?display_name=tag&amp;style=flat-square&amp;label=latest%20release" alt="Latest release"></a>
  <a href="https://github.com/CatStack-pixe/Kairos/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/CatStack-pixe/Kairos/ci.yml?branch=main&amp;style=flat-square&amp;label=build" alt="Build"></a>
  <a href="https://github.com/CatStack-pixe/Kairos/blob/main/LICENSE"><img src="https://img.shields.io/github/license/CatStack-pixe/Kairos?style=flat-square" alt="MIT License"></a>
</p>

Kairos is an offline-first birthday calendar for Android and iOS with Gregorian and Chinese lunar dates, private reminders, and customizable photo themes.

**[Download the signed APK](https://github.com/CatStack-pixe/Kairos/releases/latest)** &middot; [Releases](https://github.com/CatStack-pixe/Kairos/releases) &middot; [License](LICENSE)

## Features

- Organize birthdays using Gregorian and Chinese lunar dates, with configurable leap-month rules.
- Browse a monthly calendar, birthday markers, and an upcoming events list.
- Keep people profiles with notes, custom details, groups, and avatars.
- Set private, configurable local reminders for upcoming birthdays.
- Personalize the app with photo backgrounds, image-based colors, and adjustable appearance controls.
- Back up and restore calendar data and selected images with JSON files.
- Use Kairos on Android and iOS, built with Kotlin Multiplatform and Compose Multiplatform.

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
