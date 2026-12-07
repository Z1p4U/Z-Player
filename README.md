# Z Player

Z Player is an offline-first Android video player built with Kotlin, Jetpack Compose, and AndroidX Media3. The project starts from the supplied Figma screen export and is organized into phases so features can be expanded without losing track of what has been completed.

## Run the existing APK on a phone

Z Player runs on **Android 8.0 (API 26) or newer**. To use the existing build, copy `ZPlayer.apk` from the project root to your phone, open it in Files and tap **Install**. If Android prompts you, allow Files to install this APK. Open **Z Player** and grant video access to browse your folders.

## Build requirements

| Component | Version for this project |
| --- | --- |
| Java Development Kit | **JDK 17** is the minimum for the build. The app compiles Java source for version 17. |
| Android SDK | Install **SDK Platform 37.0** (Android 17) and **SDK Build-Tools 36.0.0**. The app targets API 36 and supports devices back to API 26. |
| Gradle | The included wrapper downloads **Gradle 9.4.1**. The project pins Android Gradle Plugin **9.2.1** and the Kotlin Compose compiler plugin **2.2.10**. |
| Android Studio (optional) | **Panda 4 (2025.3.4)** is the first version that supports this project's Android Gradle Plugin. |

The first build needs internet access to fetch the wrapper and dependencies. Once they are cached and the SDK is installed, you can add `--offline` to the build commands. Video playback works offline. [Android build tool requirements](https://developer.android.com/build/releases/agp-9-2-0-release-notes#compatibility) · [Android Studio compatibility](https://developer.android.com/build/releases/about-agp#android_gradle_plugin_and_android_studio_compatibility)

## Run from Android Studio

1. Open the **ZPlayer** folder containing `settings.gradle.kts`.
2. In **Tools → SDK Manager**, install the SDK Platform and Build-Tools listed above, plus **Android SDK Platform-Tools**. Select **Show Package Details** if the exact version is hidden. Select the Gradle JDK in **Settings → Build, Execution, Deployment → Build Tools → Gradle**, then sync the project.
3. Connect a phone with **USB debugging** enabled and accept the authorization prompt, or start an API 26+ emulator from **Device Manager**.
4. Select the **app** configuration and your device, then click **Run ▶**. Android Studio builds, installs and launches the app.

## Build and run from a terminal

Run these commands in the **ZPlayer** project root. Set `JAVA_HOME` to your JDK directory and `ANDROID_HOME` to your Android SDK directory. For the device commands, add the SDK's `platform-tools` folder to `PATH`. In Windows PowerShell, use `.\gradlew.bat` wherever the examples use `./gradlew`.

If you use the Android SDK Command-Line Tools on their own, install the packages with `sdkmanager` and accept the SDK licenses when prompted.

```sh
sdkmanager "platforms;android-37.0" "build-tools;36.0.0" "platform-tools"
```

| Build | Command | Generated APK |
| --- | --- | --- |
| Debug, with developer tooling | `./gradlew :app:assembleDebug` | `app/build/outputs/apk/debug/app-debug.apk` |
| Optimized personal build, with R8 and resource shrinking | `./gradlew :app:assemblePersonal` | `app/build/outputs/apk/personal/app-personal.apk` |

To run the debug build, connect one authorized phone or start one emulator. Check that it appears as `device`, then install and launch Z Player.

```sh
adb devices
./gradlew :app:installDebug
adb shell am start -n com.zplayer.offline/.MainActivity
```

Both variants use the same Media3 playback engine and Android codecs. The personal build uses your local debug signing key. Keep that key to install future updates over the same app.

## Where to edit a screen

The Kotlin source starts in [app/src/main/java/com/zplayer/offline](app/src/main/java/com/zplayer/offline). `MainActivity.kt` opens the app. [ZPlayerApp.kt](app/src/main/java/com/zplayer/offline/ui/ZPlayerApp.kt) connects the four tabs to playback and owns the state shared across tabs.

| Screen | Source |
| --- | --- |
| Library overview, video search and filters | [screens/library](app/src/main/java/com/zplayer/offline/ui/screens/library) |
| Folder list, folder contents and filters | [screens/folders](app/src/main/java/com/zplayer/offline/ui/screens/folders) |
| History and favorites | [HistoryScreen.kt](app/src/main/java/com/zplayer/offline/ui/screens/history/HistoryScreen.kt) |
| Playlists and the videos in one playlist | [screens/playlists](app/src/main/java/com/zplayer/offline/ui/screens/playlists) |
| Landscape player, controls and swipe preview | [screens/player](app/src/main/java/com/zplayer/offline/ui/screens/player) |
| Settings menu and individual settings pages | [screens/settings](app/src/main/java/com/zplayer/offline/ui/screens/settings) |

For a change that affects several screens, start with the shared [video rows and tiles](app/src/main/java/com/zplayer/offline/ui/components/VideoItems.kt), [selection actions](app/src/main/java/com/zplayer/offline/ui/selection), or [media storage and playback services](app/src/main/java/com/zplayer/offline/media).

## Current features

- Folders is the startup tab. Folder rows and grid tiles use folder icons. Pull down at the top of Library, Folders, History, or an open folder to refresh.
- A library overview with continue watching, recently added videos, folder and favorites shortcuts, and an internal storage meter. View all opens the searchable video list with sort, filter, list/grid and last-played controls.
- Android system picker for opening a single video without granting library-wide access.
- Media3 playback that opens in landscape, with play/pause, ±10 second seek, timeline seek, playback speed, fit/fill/zoom display modes, and controls that hide while watching.
- Pinch to shrink or enlarge the picture from 50% to 400%. Choosing a screen-fit mode resets pinch zoom. Swipe horizontally to seek. On the left, swipe up or down for media volume. On the right, swipe up or down for player brightness. Settings → Video Player lets you assign either control to each side.
- Optional saved positions with a per-video “Resume” or “Start over” prompt. Turning the setting off removes saved resume positions while keeping history.
- Player options for night dimming, mute, sleep timer, A–B repeat, decoder choice, and screen fit.
- Embedded audio and subtitle track selection.
- HW, HW+ (Android's default decoder order), and software-preferred decoder modes with fallback. The decoder menu shows the codec Android actually initialized for the current video.
- Dark theme by default, with a light theme option; theme, decoder, and resume preferences persist on the device.
- Figma-aligned settings categories for General, Appearance, Video Player, Audio, Subtitles, Playback, File Management, Privacy, Notifications, and About.
- A custom adaptive launcher icon and matching in-app brand mark.

## Library and playback

Long-press a folder or video to select it in place. Tap other rows to add or remove them. The count shows how many items are selected in the current list. For one item, the top bar offers Play, Details and More. More includes HW/HW+/SW playback, sharing, thumbnail rebuilding, favorites and hiding. The bottom bar offers Select all, Move, Copy, Add to playlist, Rename and Delete. With multiple items selected, Select all and Delete stay available. Library → Playlists lets you create, rename, play and delete playlists or remove individual entries.

Move, Copy, Rename and Delete use Android's storage permissions. Folder changes apply to the directory and its contents, including nested files. Folder moves use the same storage volume. Android may ask you to choose a source or destination directory or confirm changes to another app's media. Rename acts on one selected item at a time. Hidden items can be restored through Settings → File Management.

Playback follows the order of the current list. The landscape player places a circular seek bar above a centered previous, play/pause and next row. Lock is on the left, with screen fit and picture-in-picture on the right. Playback buttons highlight when pressed. While controls are locked, tap the closed padlock at the upper left to unlock. Player menus slide in from the right over the video with a 20% black background. Audio tracks and subtitles have separate controls. The top chevron expands shortcuts for brightness, playback speed, night mode and the other player tools. Playback also includes frame previews during seeking, brightness, repeat, picture-in-picture on supported devices, and local SRT, VTT, SSA and ASS subtitles. Settings → Audio enables background playback and media controls. Settings → Playback controls resume prompts, default speed and automatic next video.

## Security and offline behavior

- The app does not request `INTERNET`, and it has no ads or analytics SDKs.
- Android backup is disabled and cleartext traffic is disabled.
- Video library permission is requested only when the user asks to scan the library. The system document picker can open a chosen URI without broad video-library access.
- The app does not upload videos or execute their contents. Media parsing and decoding still rely on Android and Media3, so a malformed file or platform codec defect can still cause a crash or expose a platform vulnerability.
- The software-preferred mode uses software codecs that are already available on the device. It does not bundle a separate decoder, and the actual codec used can vary by device and file.

These measures reduce exposure; they cannot guarantee that every video is virus-free or that the app has no bugs. Android 15 emulator checks covered upgrading the optimized 0.2.2 installation, gesture assignments, playlist playback, and file changes on synthetic media. Directory tests included a nested subtitle file. Physical devices and other formats can use different codecs.
