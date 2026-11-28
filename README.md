# Kairos

Kairos is an offline-first birthday calendar for Android and iOS, built with Kotlin Multiplatform and Compose Multiplatform.

## Features

- Gregorian and Chinese lunar birthdays with configurable leap-month behavior.
- Monthly calendar, lunar date labels, birthday markers, and upcoming birthday list.
- People records with contact details, notes, custom fields, and circle membership.
- Local avatar files shown in birthday rows and calendar cells, with image data included in backups.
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

```shell
gradlew.bat jvmTest
gradlew.bat assembleDebug
```

The Android build requires Android SDK 36. On macOS with Xcode installed, build the iOS simulator framework with:

```shell
bash gradlew jvmTest linkDebugFrameworkIosSimulatorArm64
```

## Android Notification Surfaces

Kairos schedules standard Android event notifications and exposes `AndroidNotificationSurfaceAdapter` for public platform-specific styling. Whether a device OS promotes a notification into a capsule or floating surface is controlled by that OS. The standard notification remains the fallback.
