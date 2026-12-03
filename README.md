# SONORA Android (starter project)

Android Studio source for a native local-audio player, based on the supplied SONORA web player assets. It uses Android's Storage Access Framework for user-selected audio and AndroidX Media3 for playback in a `MediaSessionService`.

## Repository structure

```text
sonora-android/
├── .github/
│   └── workflows/
│       └── android.yml            # GitHub Actions: build APK + upload artifact
├── app/
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/sonora/player/
│       │   ├── MainActivity.kt    # Native library and transport UI
│       │   └── PlaybackService.kt # Media3 playback + system media session
│       ├── res/values/styles.xml
│       └── assets/web-player/     # Supplied web player source assets
├── build.gradle.kts
├── settings.gradle.kts
├── .gitignore
└── README.md
```

## Included

- Android Studio project structure (Gradle Kotlin DSL).
- Local audio selection through the system document picker; selected files are played from their granted `content://` URIs.
- Media3 `ExoPlayer` and `MediaSessionService`, which maintain playback outside the Activity and provide Android media notification, lock-screen and headset controls while playing.
- Play/pause, previous/next, queue selection, track list, and audio-focus/noisy-route handling.
- The supplied `index.html` and `manifest.webmanifest` are preserved at `app/src/main/assets/web-player/` as the web UI reference/source assets.

## Open and build locally

1. Open this folder in Android Studio (Giraffe or newer recommended) and allow Gradle sync.
2. Install/run the `app` configuration on an Android device or emulator (API 23+).
3. Tap **Add music** and select one or more audio files. Grant notification permission when Android asks (Android 13+).

Where Gradle and an Android SDK are installed, run `gradle assembleDebug` from this directory. The APK output is `app/build/outputs/apk/debug/app-debug.apk`.

## Upload to GitHub and use Actions

Create a new empty GitHub repository, then upload/push the contents of this `sonora-android` folder to its default branch (`main` or `master`). The workflow in `.github/workflows/android.yml` runs on pushes and pull requests to those branches, and can also be started manually from the repository's **Actions** tab using **Android CI → Run workflow**. It installs Java 17 and Android SDK 35, builds the debug APK, and uploads `app-debug.apk` as the `sonora-debug-apk` artifact for 14 days. Open a completed workflow run and download the artifact from its **Artifacts** section.

No signing key or repository secret is needed for this debug build. It is not a Play Store release APK; release signing can be configured separately when needed.

## Notes / next integration step

This starter deliberately puts the reliable audio engine and Android system controls in native Media3. It currently presents a compact native player screen; it does not yet port the supplied SONORA glass UI or import the web player’s IndexedDB library/playlists. The supplied HTML remains bundled as reference material. Connecting the complete web UI to the native service requires adapting the existing JavaScript player to send queue, seek and transport changes through a WebView bridge and migrating its browser-stored audio library to Android document URIs.

Notification behavior is subject to Android system settings and notification permission. Media3 manages the media notification while a session is actively playing; Android may remove it after playback has been paused/stopped for an extended time, as designed by the platform.
