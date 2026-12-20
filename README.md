<div align="center">

  <p align="center">
  <img src="src/assets/images/ReSic-Banner.png"
       alt="ReSic Music Player"
       width="100%">
</p>

  <h1>ReSic — Music Player</h1>
  <p><strong>Your Music. Your Atmosphere. Your Experience.</strong></p>

  <p>
    <a href="https://github.com/John616-oss/ReSic/actions/workflows/android-build.yml">
      <img src="https://img.shields.io/github/actions/workflow/status/John616-oss/ReSic/android-build.yml?branch=main&label=Android%20CI&logo=githubactions&style=for-the-badge" alt="Android CI">
    </a>
    <a href="https://github.com/John616-oss/ReSic/releases/latest">
      <img src="https://img.shields.io/github/v/release/John616-oss/ReSic?display_name=tag&style=for-the-badge&logo=github" alt="Latest release">
    </a>
    <a href="https://github.com/John616-oss/ReSic/stargazers">
      <img src="https://img.shields.io/github/stars/John616-oss/ReSic?style=for-the-badge&logo=github" alt="GitHub stars">
    </a>
    <a href="https://github.com/John616-oss/ReSic/network/members">
      <img src="https://img.shields.io/github/forks/John616-oss/ReSic?style=for-the-badge&logo=github" alt="GitHub forks">
    </a>
  </p>

  <p>
    <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android">
    <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin">
    <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square" alt="Jetpack Compose">
    <img src="https://img.shields.io/badge/Build-Gradle-02303A?style=flat-square&logo=gradle" alt="Gradle">
    <a href="LICENSE">
      <img src="https://img.shields.io/badge/License-MIT-blue.svg?style=flat-square" alt="MIT License">
    </a>
  </p>
</div>

---

## About

**ReSic** is a dark-glass audiophile music player focused on an immersive listening experience. The project combines local device audio playback, multiple Now Playing layouts, audio equalization, listening analytics, and online music discovery through YouTube Data API v3.

## Features

- **Local music playback** — play audio stored on your device.
- **Three Now Playing layouts** — Default, Vinyl, and Poster.
- **5-band equalizer** — adjust the listening experience.
- **Listening analytics** — view listening activity.
- **Online music discovery** — discover music using YouTube Data API v3.
- **Dark-glass interface** — a dark visual style designed around music and album artwork.

## Screenshots

<h2 align="center">🎧 ReSic Player Experience</h2>

<p align="center">
  Three immersive ways to experience your music.
</p>

<table>
  <tr>
    <td align="center">
      <strong>Fullscreen</strong><br/>
      <img src="src/resic-player-dynamic.jpg" width="100%" alt="ReSic Dynamic Player"/>
    </td>
    <td align="center">
      <strong>Vinyl</strong><br/>
      <img src="src/resic-player-vinyl.jpg" width="100%" alt="ReSic Vinyl Player"/>
    </td>
    <td align="center">
      <strong>Classic</strong><br/>
      <img src="src/resic-player-classic.jpg" width="100%" alt="ReSic Fullscreen Player"/>
    </td>
  </tr>
</table>
<!-- Example:
<p align="center">
  <img src="assets/screenshots/home.png" width="24%" alt="Home screen">
  <img src="assets/screenshots/now-playing.png" width="24%" alt="Now Playing screen">
  <img src="assets/screenshots/vinyl.png" width="24%" alt="Vinyl player">
  <img src="assets/screenshots/equalizer.png" width="24%" alt="Equalizer">
</p>
-->

## Technology

### Native Android app
- Kotlin
- Jetpack Compose
- Material 3
- AndroidX Media3 / ExoPlayer
- MediaSessionService
- Room Database
- DataStore
- Coil
- Retrofit and OkHttp
- Hilt

### Web experience
- TypeScript
- Web Audio API
- 5-band equalizer
- MediaSession integration

## Download

- **Latest release:** [Download from GitHub Releases](https://github.com/John616-oss/ReSic/releases/latest)
- **Development APK:** [Open GitHub Actions](https://github.com/John616-oss/ReSic/actions), select a successful workflow run, then download the `ReSic-debug-apk` artifact.

GitHub Actions artifacts are temporary build outputs and are retained for 30 days by the current workflow.

## Build from source

### Requirements
- Android Studio
- JDK 17
- Android SDK

### Clone the repository

```bash
git clone https://github.com/John616-oss/ReSic.git
cd ReSic
```

### Run unit tests

```bash
./gradlew testDebugUnitTest
```

### Build the debug APK

```bash
./gradlew assembleDebug
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## GitHub Actions

The repository includes an automated workflow at `.github/workflows/android-build.yml`.

The workflow runs unit tests and builds the debug APK when changes are pushed to `main`, when a pull request targets `main`, or when manually started using `workflow_dispatch`. It also contains release-build and GitHub Release steps.

For signed release builds, configure the signing secrets documented in the workflow and repository setup.

## YouTube Data API

ReSic uses YouTube Data API v3 for online music discovery and metadata. When a YouTube track is played, audiovisual playback is rendered in a visible, unobstructed official YouTube IFrame embedded player (minimum `200×200dp`, no hidden overlay) floating above the active screen including Now Playing. ReSic does not extract YouTube audio streams, bypass advertisements, or cache copyrighted YouTube content.

### Securing your API key

Client-side keys (`YOUTUBE_API_KEY` in Android `BuildConfig` and `VITE_YOUTUBE_API_KEY` in the web bundle) can be extracted from compiled apps. Until requests are moved behind a backend proxy, apply all of the following restrictions in **Google Cloud Console → APIs & Services → Credentials**:

- **Android app restriction:** Restrict the Android key to package name `com.resic.music` (and `com.resic.music.debug` for debug builds) plus your signing keystore SHA-1 fingerprint(s).
- **Web HTTP referrer restriction:** Restrict the web key to your deployed origin(s) (e.g., `https://yourdomain.example/*` and `http://localhost:*/*` for local development only).
- **API restriction:** Limit each key strictly to **YouTube Data API v3**.
- **Quota & billing alerts:** Set a daily quota cap and configure budget/quota alerts so unexpected spikes are caught immediately.
- **Never commit keys:** Keep keys in `local.properties`, `.env` (gitignored), or CI secrets — never in source control.

## Contributing

Suggestions, bug reports, and contributions are welcome. Please open an issue to discuss a significant change before submitting a pull request.

## License

Licensed under the [MIT License](LICENSE). Copyright (c) 2026 John616-oss.

---

<div align="center">

  **ReSic**

  *Your Music. Your Atmosphere. Your Experience.*

  Made with ❤️ by [John616-oss](https://github.com/John616-oss)

</div>
