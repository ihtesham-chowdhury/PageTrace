# PageTrace

PageTrace is a standalone Android reading tracker with a book shelf, reading sessions and statistics.

## Latest release

Version 1.0.7 includes Timber and Minimal session designs, shelf refinements and reading sync integration.
Download the APK from the GitHub Releases page.

## Build

Open the project in Android Studio with JDK 17 or newer and Android SDK 36.
Run `gradlew.bat assembleDebug` on Windows or `./gradlew assembleDebug` on Unix.
Shared sources and resources are included under `shared/mezura/src/main`.
PageTrace-specific overrides are under `shared-overrides/kotlin`.
Configure your own signing credentials locally for a release build.
