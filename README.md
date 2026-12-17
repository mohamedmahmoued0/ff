# YoloAim (Android/Kotlin starter)

- Minimum Android: 8.0 / API 26
- No Root, no AccessibilityService, no JitPack NCNN dependency.
- Screen capture uses MediaProjection and the overlay uses SYSTEM_ALERT_WINDOW.
- `YoloDetector.detect()` currently returns an empty list safely. Therefore this project
  can start the capture/overlay flow but does **not** perform object detection yet.
- The capture lifecycle includes guards against duplicate permission requests, duplicate
  service starts, and repeated cleanup callbacks.
- No AccessibilityService is declared or used.

## Optional model export (on a machine with Python)

```bash
python -m pip install --upgrade ultralytics
yolo export model=yolov8n.pt format=ncnn
```

Ultralytics normally creates a directory such as `yolov8n_ncnn_model/` containing
`*.param` and `*.bin`. Copy the matching files to:

`app/src/main/assets/yolov8n.param`
`app/src/main/assets/yolov8n.bin`

Exporting the model alone does not add an NCNN runtime. Build or obtain a compatible
Android NCNN JNI library yourself and place it under `app/src/main/jniLibs/<abi>/`,
then implement the JNI bridge and inference/post-processing in `YoloDetector.kt`.
Do not add a JitPack dependency.

## Build

Open the folder in Android Studio, or run:

```bash
gradle :app:assembleDebug
```

GitHub Actions builds the debug APK and uploads it as `YoloAim-debug-apk`.


## Important validation note

The source was reviewed and the capture lifecycle was hardened, but this environment did
not have Gradle or the Android SDK installed, so a fresh APK build could not be run here.
Please build it in Android Studio and share the Logcat error if it still closes.
