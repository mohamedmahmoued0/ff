# YoloAim

Android starter project with a simple running/stopped status screen and MediaProjection foreground-service lifecycle.

## Build APK with GitHub Actions

1. Upload the **contents of this folder** to the root of your GitHub repository (so `.github/` and `app/` are at the repository root).
2. Open the repository's **Actions** tab.
3. Select **Android CI** and choose **Run workflow**, or push a commit.
4. When the run finishes successfully, open the run and download the `YoloAim-debug-apk` artifact.

## Current functionality and limitations

- The app requests Android screen-capture permission and starts a foreground service.
- The status panel displays green while the capture service reports that its virtual display started, and red when stopped or failed.
- The app includes a stop button and refreshes its displayed status when returning from Android settings.
- `YoloDetector.detect()` is intentionally a placeholder and returns an empty list. No object detection or automatic aiming functionality is implemented.
- This project has not been device-tested. A successful GitHub build only confirms compilation; test installation and screen-capture permission on the target phone.

## Requirements

- Android Studio is not required on your PC if you use the included GitHub Actions workflow.
- Minimum Android version: Android 8.0 (API 26).
- The workflow builds a debug APK using Java 17, Gradle 8.2, and Android SDK 34.
