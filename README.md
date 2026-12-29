# MaYCaM Native — Kotlin Android

MaYCaM is being rebuilt as a native Android camera application. This project replaces the previous Python/Kivy/Plyer/Buildozer prototype with Kotlin, Jetpack Compose and CameraX.

## Included in this first native foundation

- In-app CameraX live preview (not an external camera intent).
- Photo capture saved to `Pictures/MaYCaM` through MediaStore.
- Video recording saved to `Movies/MaYCaM` through CameraX VideoCapture.
- Runtime camera and microphone permissions. If microphone permission is denied, video can still be recorded without audio.
- Front/back camera switching.
- Torch toggle and photo flash setting.
- Zoom slider, clamped to the device's supported zoom range.
- A simple in-app media list for images and videos, with open-in-viewer action.
- Dark Compose interface.
- GitHub Actions debug APK workflow with Gradle dependency caching and concise failure diagnostics.

## Technology

- Kotlin 2.5.0 (latest stable checked 2026-12-29)
- Android Gradle Plugin 9.5.3 (latest stable checked 2026-12-29)
- Gradle 9.6.0
- Jetpack Compose BOM 2026.12.00
- AndroidX Core KTX 1.20.0
- Activity Compose 1.13.1
- CameraX 1.7.0 (latest stable)
- JDK 17
- compileSdk 37.2 / targetSdk 36 / minSdk 24

## Build with GitHub Actions

1. Upload the contents of this folder to the root of your MaYCaM repository.
2. Push to `main` or `master`.
3. Open **Actions → MaYCaM Native Android Build**.
4. Download the `MaYCaM-Native-debug` artifact after a successful run.
5. If it fails, download `MaYCaM-Native-build-diagnostics`; it contains the captured Gradle log.

The workflow uses Gradle's dependency cache. The first build downloads Android/Gradle dependencies; later builds should be faster when dependencies remain unchanged.

> The workflow's checkout step initializes Git as SHA-256 to match the object format reported by the previously supplied repository logs. If the repository is converted back to SHA-1, replace that step with `actions/checkout`.

## Build locally

Open this folder in a recent Android Studio version with Android SDK 37.2 and JDK 17 installed, or run:

```bash
gradle --version
gradle assembleDebug
```

The first build needs internet access to download Gradle 9.6.0, Android SDK 37.2, plugins and Android dependencies. The project uses fixed stable versions rather than dynamic `+` versions to keep builds reproducible.

## Important scope and device testing

This is the first native migration foundation, not a claim that all camera hardware features have been verified. CameraX chooses supported stream combinations per device. Resolution/quality selection, advanced manual ISO/shutter/focus, RAW/DNG, stabilization, 4K selection and editing are not implemented yet. The gallery list is a lightweight MediaStore browser and delegates full playback/viewing to the device's media viewer.

Test photo capture, video with/without microphone permission, front/back switching, flash availability, zoom limits and gallery access on the target Android devices before publishing a release build.


AGP 9 built-in Kotlin migration: removed org.jetbrains.kotlin.android plugin; Kotlin is provided by AGP. Kept org.jetbrains.kotlin.plugin.compose for Compose compiler integration. Removed legacy android.kotlinOptions block; JVM target follows Java compileOptions (17).
