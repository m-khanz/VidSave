# VidSave

Paste a video link, tap **Download**. One Kotlin Multiplatform app; the screen is shared.

## Android

Everything happens on the phone: yt-dlp and ffmpeg are inside the app, and yt-dlp updates itself daily.
Videos go to **Downloads**. Needs Android 10 or newer.

Build with `./gradlew :composeApp:assembleRelease` (JDK 21), or open the folder in Android Studio.
The APK is in `composeApp/build/outputs/apk/release`. Raise `versionCode` for each new version.
To update phones that already have the app, put your private `vidsave.keystore` in `composeApp/` first. It is not in git.

## iOS

Also entirely on the phone: Python and yt-dlp are inside the app, yt-dlp updates itself daily, and Apple's
AVFoundation joins video and sound. Videos go to **Files › On My iPhone › VidSave**. Needs iOS 16 or newer.
Keep the app open while it downloads; iOS pauses apps in the background.

**On a Mac** (Xcode 16+, JDK 21): run `iosApp/setup.sh` once, open `iosApp/iosApp.xcodeproj`, choose your team
under Signing & Capabilities, and press Run.

**Without a Mac:** push this folder to GitHub. The "iOS app" action builds `VidSave.ipa`, unsigned. A tool such as
Sideloadly signs it with an Apple ID and installs it from Windows or Mac.

## Code

| Where | What |
|---|---|
| `composeApp/src/commonMain` | The screen |
| `composeApp/src/androidMain` | Android download and saving |
| `composeApp/src/iosMain` | iOS saving, joining video and sound |
| `iosApp/python/vidsave.py` | yt-dlp settings and updates on iOS |
| `iosApp/iosApp` | Swift start-up code and the bridge to Python |

Only download videos you have the right to save.
