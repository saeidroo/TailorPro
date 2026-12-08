# TailorPro

TailorPro is an offline-first Android tailoring workspace built with Kotlin, Jetpack Compose and a local pattern-design engine.

## Android project

The repository follows the Android Gradle project layout:

- `app/src/main/java`: Android/Kotlin application source.
- `app/src/main/assets`: bundled HTML, JavaScript and model/catalog data.
- `app/src/main/res`: Android resources, icons, splash artwork and themes.
- `app/src/test`: JVM unit tests.
- `app/src/androidTest`: reserved for emulator/device tests.
- `docs`: architecture, measurement, pattern-engine and release documentation.
- `external/SewFormer`: pinned research submodule; not an Android runtime dependency.

## Build

Requires JDK 17 and Android SDK Platform 36.

On macOS/Linux:
```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:bundleRelease
```

On Windows:
```bat
gradlew.bat :app:testDebugUnitTest
gradlew.bat :app:assembleDebug
gradlew.bat :app:bundleRelease
```

Outputs:
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release AAB: `app/build/outputs/bundle/release/app-release.aab`

A release bundle is unsigned unless the upload keystore environment variables documented in [the Android build and release guide](docs/ANDROID_PROJECT_LAYOUT_AND_RELEASE_FA.md) are configured. Never commit a keystore or signing password.

## Current development status

The app project structure and Gradle build/release configuration are prepared. The pattern engine remains under active validation. The three initial native women's blocks are `w_blouse`, `w_shirt` and `w_tunic`; they are not to be treated as production-certified cutting patterns until geometry, fit, seam walking and the complete test suite pass.

SewFormer is a research reference only. Its Python/PyTorch environment and model weights are not bundled into the Android application. Review code, model and dataset licenses before any redistribution.

See [README.fa.md](README.fa.md) for the Persian overview and [the Android project layout and release guide](docs/ANDROID_PROJECT_LAYOUT_AND_RELEASE_FA.md) for the detailed folder map, build steps and store-signing setup.
