# Spliit for Android

This is the Jetpack Compose Android port of the iOS app in the parent directory. It was bootstrapped from [android-template](https://github.com/msfjarvis/android-template).

## Build and test

From this directory, with a JDK and Android SDK installed:

```sh
./gradlew :android:assembleDebug
./gradlew :android:testDebugUnitTest
./gradlew spotlessCheck
```

The debug APK is in `android/build/outputs/apk/debug/`. The version catalog and Android SDK versions are defined in `gradle/libs.versions.toml` and `settings.gradle.kts`.

## Status

The port is in progress and is not ready for release. The application ID is still the template ID. Group lists and participant identity are stored locally; do not uninstall or clear app data if the group links are not saved elsewhere. Only HTTPS instances are currently supported. Review the remaining migration work and release risks in `../slopdocs/features/android-migration.md` before distributing a build.

Receipt text recognition runs on-device. Attaching a photo uploads it to the group's server-configured storage; removing it from an expense removes its reference, not the underlying bucket object.
