# Lumen AI Android

**Target source:** Lumen AI Android 1.4.0  
**Stack:** Kotlin · Jetpack Compose · Material 3

This repository is prepared to import and build the Lumen AI Android source archive.

## Import the source

1. Download the source archive named `LumenAI-Android-1.4.0.zip` from the ChatGPT conversation.
2. Open this repository on GitHub and choose **Add file → Upload files**.
3. Upload `LumenAI-Android-1.4.0.zip` to the repository root and commit it to `main`.
4. The Android workflow detects the archive, extracts the project into the repository root, commits the extracted source tree, and runs the Android build.

The workflow intentionally excludes the archive's original workflow file so this repository's import-and-build workflow remains active.

## Build artifact

After a successful workflow run, open **Actions → Android CI → the latest run → Artifacts** and download `lumen-ai-debug-apk`. The APK path inside the build is:

`app/build/outputs/apk/debug/app-debug.apk`

## Build requirements

- JDK 17
- Android SDK Platform 37
- Android Build Tools 37.0.0
- Gradle 9.6.0

## Current status

The repository was empty when connected. An initial README and the GitHub Actions workflow have been committed. The Android application source has **not yet been uploaded**; the source ZIP must be added as described above before the workflow can compile the app.

No APK is committed to the repository. The workflow publishes the Debug APK as a downloadable Actions artifact after tests and build succeed.
