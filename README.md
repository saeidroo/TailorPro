# TailorPro

TailorPro is an offline-first Android tailoring workspace built with Kotlin and Jetpack Compose.

## Main workflow

1. Select or create a customer.
2. Choose the customer group: women's, men's or children's.
3. Select a garment model.
4. Capture or confirm only the measurements required for that model.
5. Draft and review the pattern.
6. Calculate fabric consumption from the approved pattern and fabric properties.

All body measurements are stored in centimetres. The pattern engine and its pilot blocks remain under validation; a generated pattern must not be considered production-approved until its geometry, seam walking, fit and tests pass.

## Project layout

- `app/src/main/java`: Kotlin and Android application code.
- `app/src/main/assets`: bundled offline web assets used by the pattern interface.
- `app/src/main/res`: Android resources, icons, splash artwork and themes.
- `app/src/test`: JVM unit tests.
- `app/src/androidTest`: reserved for emulator/device tests.
- `docs`: architecture, measurement, pattern-engine and release documentation.
- `assets/brand`: editable master brand artwork and export guidance.

The photo-to-pattern scanning engine, its research submodule, image-classification dataset and related UI entry have been removed. Optional customer profile pictures remain separate from pattern analysis and are not sent to an image-recognition engine.

## Build

Requires JDK 17 and Android SDK Platform 36.

macOS/Linux:
```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

Windows:
```bat
gradlew.bat :app:testDebugUnitTest
gradlew.bat :app:assembleDebug
```

Debug APK output:
`app/build/outputs/apk/debug/app-debug.apk`

See [README.fa.md](README.fa.md) and [the Android project layout guide](docs/ANDROID_PROJECT_LAYOUT_AND_RELEASE_FA.md) for Persian instructions and release preparation.
