# XVOX

Minimal offline music player — calm, focused, distraction-free listening.

This repository contains the Android app (package `com.xvox.setup`) built with Jetpack Compose. The entry point is `XvoxSetupFlow`, rendered by `MainActivity`.

## Tech stack

- Kotlin 2.0.21 with the Compose compiler plugin
- Jetpack Compose (AndroidX BOM 2024.10.01) + Material 3
- Android Gradle Plugin 8.7.3, Gradle 8.9
- Coil for image loading
- `minSdk` 24, `compileSdk` / `targetSdk` 35

## Project structure

```
XVOX/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/xvox/setup/
│       │   ├── MainActivity.kt
│       │   └── XvoxSetupFlow.kt
│       └── res/values/
├── gradle/wrapper/
├── .github/workflows/build.yml
├── build.gradle.kts
├── settings.gradle.kts
└── gradle.properties
```

## Build locally

```bash
./gradlew assembleRelease
```

The release APK is produced signed with the debug keystore so it installs for testing. For Play Store distribution, attach a real signing configuration.

## Continuous integration

Pushing to `main` triggers `.github/workflows/build.yml`, which installs the Android SDK, builds the release APK with Gradle caching enabled, and uploads the artifact.
