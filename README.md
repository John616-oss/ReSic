# ReSic Music Player

ReSic is a dark-glass audiophile music player featuring local device audio playback, 3 selectable Now Playing layouts (Default, Vinyl, Poster), real-time hardware/Web Audio equalizer, listening analytics, and policy-compliant YouTube Data API v3 music discovery.

## Architecture & Repository Layout

- **`app/src/main/java/com/resic/music/`**: Native Android project (Kotlin, Jetpack Compose, Material 3, AndroidX Media3 ExoPlayer + MediaSessionService, Room Database, DataStore, Coil, Retrofit + OkHttp, Hilt DI).
- **`.github/workflows/android-build.yml`**: Automated CI pipeline that runs unit tests, builds `app-debug.apk`, and optionally builds a signed release APK.
- **`src/`**: Interactive web experience with Web Audio API 5-band Equalizer, local file/folder scanning, MediaSession integration, and all screens.

## Building & Downloading the Android APK

### Option 1: GitHub Actions (Automatic APK)
1. Push this repository to GitHub (`main` branch) or trigger the **ReSic Android CI & APK Builder** workflow manually via `workflow_dispatch`.
2. Open the completed workflow run under **Actions** and download the **`ReSic-debug-apk`** artifact (`app/build/outputs/apk/debug/app-debug.apk`).

### Option 2: Signed Release APK (GitHub Secrets)
Configure these repository secrets in **Settings -> Secrets and variables -> Actions**:
- `KEYSTORE_BASE64`: Base64-encoded `.jks` keystore (`base64 -w 0 release.jks`)
- `KEYSTORE_PASSWORD`: Keystore password
- `KEY_ALIAS`: Signing key alias
- `KEY_PASSWORD`: Signing key password
- `YOUTUBE_API_KEY` *(optional)*: YouTube Data API v3 key for live online video discovery

### Option 3: Local Android Studio Build
1. Open the repository root in **Android Studio Ladybug+ (JDK 17)**.
2. Optional: add `YOUTUBE_API_KEY=your_key` to `local.properties` (never commit `local.properties`).
3. Build from terminal:
   ```bash
   ./gradlew testDebugUnitTest
   ./gradlew assembleDebug
   ```
   Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## YouTube API Compliance
Online discovery queries YouTube Data API v3 metadata (`videoCategoryId=10`) and launches the official YouTube embedded player / app for audiovisual playback. ReSic does not extract audio streams, bypass ads, or cache copyrighted YouTube content.
