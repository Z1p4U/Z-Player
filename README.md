# Z Player

Z Player is an offline-first Android video player built with Kotlin, Jetpack Compose, and AndroidX Media3. Version **0.7.0** adds live TV conversion, a queue menu on the Next button, a swipe timeline and steadier refresh-rate requests for camera videos. The app has no ads, music catalog or file transfer service.

## Run the existing APK on a phone

Z Player runs on **Android 8.0 (API 26) or newer**. To use the existing build, copy `ZPlayer.apk` from the project root to your phone, open it in Files and tap **Install**. If Android prompts you, allow Files to install this APK. Open **Z Player** and grant video access to browse your folders.

## Build requirements

| Component | Version for this project |
| --- | --- |
| Java Development Kit | **JDK 17** is the minimum for the build. The app compiles Java source for version 17. |
| Android SDK | Install **SDK Platform 37.1** and **SDK Build-Tools 36.0.0**. The app targets Android 17 (API 37) and supports devices back to Android 8.0 (API 26). |
| Gradle | The wrapper downloads and verifies **Gradle 9.9.4**. The project uses Android Gradle Plugin **9.5.3** with **2.5.0** for both Kotlin and its Compose compiler plugin. |
| Android Studio (optional) | **Rabbit 2 (2026.2.2)** or a newer version that supports Android Gradle Plugin 9.5. |

The first build needs internet access to fetch the wrapper and dependencies. Once they are cached and the SDK is installed, you can add `--offline` to the build commands. Video playback works offline. [Android build tool requirements](https://developer.android.com/build/releases/agp-9-5-0-release-notes#compatibility) · [Android Studio compatibility](https://developer.android.com/build/releases/about-agp#android_gradle_plugin_and_android_studio_compatibility)

## Run from Android Studio

1. Open the **ZPlayer** folder containing `settings.gradle.kts`.
2. In **Tools → SDK Manager**, install the SDK Platform and Build-Tools listed above, plus **Android SDK Platform-Tools**. Select **Show Package Details** if the exact version is hidden. Select the Gradle JDK in **Settings → Build, Execution, Deployment → Build Tools → Gradle**, then sync the project.
3. Connect a phone with **USB debugging** enabled and accept the authorization prompt, or start an API 26+ emulator from **Device Manager**.
4. Select the **app** configuration and your device, then click **Run ▶**. Android Studio builds, installs and launches the app.

## Build and run from a terminal

Run these commands in the **ZPlayer** project root. Set `JAVA_HOME` to your JDK directory and `ANDROID_HOME` to your Android SDK directory. For the device commands, add the SDK's `platform-tools` folder to `PATH`. In Windows PowerShell, use `.\gradlew.bat` wherever the examples use `./gradlew`.

If you use the Android SDK Command-Line Tools on their own, install the packages with `sdkmanager` and accept the SDK licenses when prompted.

```sh
sdkmanager "platforms;android-37.1" "build-tools;36.0.0" "platform-tools"
```

| Build | Command | Generated APK |
| --- | --- | --- |
| Debug, with developer tooling | `./gradlew :app:assembleDebug` | `app/build/outputs/apk/debug/app-debug.apk` |
| Optimized personal build, with R8 and resource shrinking | `./gradlew :app:assemblePersonal` | `app/build/outputs/apk/personal/app-personal.apk` |
| Playback and TV tests | `./gradlew :app:testDebugUnitTest` | `app/build/reports/tests/testDebugUnitTest/index.html` |
| Android lint checks | `./gradlew :app:lintDebug :app:lintPersonal` | `app/build/reports/lint-results-*.html` |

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
| Google Cast, DLNA discovery and temporary video links | [media/cast](app/src/main/java/com/zplayer/offline/media/cast) |
| FFmpeg decoding, Android encoding and live TV segments | [media/cast/transcode](app/src/main/java/com/zplayer/offline/media/cast/transcode) |
| Settings menu and individual settings pages | [screens/settings](app/src/main/java/com/zplayer/offline/ui/screens/settings) |

For a change that affects several screens, start with the shared [video rows and tiles](app/src/main/java/com/zplayer/offline/ui/components/VideoItems.kt), [selection actions](app/src/main/java/com/zplayer/offline/ui/selection), or [media storage and playback services](app/src/main/java/com/zplayer/offline/media).

## Current features

- Folders is the startup tab. Folder rows and grid tiles use folder icons. Pull down at the top of Library, Folders, History, or an open folder to refresh.
- A library overview with continue watching, recently added videos, folder and favorites shortcuts, and an internal storage meter. View all opens the searchable video list with sort, filter, list/grid and last-played controls.
- Android system picker for opening a single video without granting library-wide access.
- Landscape playback with a seek bar, speed from 0.5× to 4×, and Fit, Fill and Zoom modes. Under **Settings → Player**, set double-tap jumps to 5, 10, 15, 30 or 60 seconds and choose when to hide controls.
- Use the picture-in-picture button on supported devices. On Android 12 or newer, enable **Settings → Player → Picture-in-picture when going Home** to enter automatically while a video is playing with controls unlocked and no panel open. The switch is off by default.
- Tap the top chevron and **Customize** to move shortcuts up or down, add or remove tools, or hide labels and the video title. Changes persist. **Player options → Customize controls** also opens this panel.
- While swiping to seek, a progress bar and timestamps appear even with the controls hidden. Releasing the swipe seeks once. For high-frame-rate or large videos, previews start later and update less often to reduce competition with playback.
- Hold **Next** to open **Playback order**, including at the end of the queue. Normal uses the regular autoplay preference. Loop one replays the current video. Loop all wraps the current list. Shuffle plays the current item first and randomizes the remaining items once. Previous retraces that order. This choice lasts until you exit the player. Set a permanent repeat preference in **Settings → Playback**.
- Fast seeking is on by default for swipes, double-taps and timeline jumps. Turn it off in **Settings → Player** for precise jumps. The same page lets you turn off thumbnail decoding while keeping the timestamp visible during a drag.
- Open **Player options → Bookmarks** to save the current moment. Tap a timestamp to jump back to it, or use its trash button to remove it. Bookmarks stay with the video across app restarts.
- Pinch to shrink or enlarge the picture from 50% to 400%. Choosing a screen-fit mode resets pinch zoom. Swipe horizontally to seek. On the left, swipe up or down for media volume. On the right, swipe up or down for player brightness. Settings → Player lets you assign either control to each side.
- Hold the video to start temporary 1.5× playback by default. Keep holding and slide right for 2×, 3× or 4×, or left for 1×, 0.75× or 0.5×. A bar highlights the active speed. Releasing restores your selected playback speed. Hold a player button for its tooltip. With system touch feedback enabled, the app requests a light 1 ms vibration.
- Optional saved positions with a per-video “Resume” or “Start over” prompt. Turning the setting off removes saved resume positions while keeping history.
- Player options for night dimming, mute, sleep timer, A–B repeat, decoder choice, and screen fit.
- Embedded audio and subtitle track selection.
- HW prefers Android hardware decoders, and HW+ uses Android's default decoder order. SW tries bundled FFmpeg video and audio decoders first, with Android software-preferred fallback for other formats. If HW or HW+ fails to initialize or decode, Z Player retries once in SW for the current video without changing your preferred mode. Change this under **Settings → Decoder → Retry with SW**. Open the decoder menu to see the active decoder or retry your preferred mode.
- Dark and light themes with an optional system setting. Z Player saves the theme, decoder and resume preferences locally.
- **Settings → List** manages folder and library layouts, thumbnails, extensions and hidden items. **General** contains theme, accent and text size. **Audio** contains background playback and language preferences.
- A custom adaptive launcher icon and matching in-app brand mark.

## Customize playback

| Where | What changes |
| --- | --- |
| Settings → Player → Control shading | Choose Off, Light, Balanced or Strong. Light is the default. The center of the frame stays clear. Customize on the expanded toolbar also cycles through these choices. |
| Settings → Decoder → Steady refresh rate | On Android 11 and up, request a consistent refresh rate when a camera clip switches between faster and slower sections. This is on by default during normal-speed playback. Android decides whether to honor the request. |
| Decoder name in the player | Check the codec, reported source frame rate, rendered frames and dropped frames. The source rate can be an average. Counts apply to this decoder session and do not measure the phone display's refresh rate. |
| Settings → Player → Gestures | Pick the start speed for holding the screen, the double-tap jump and how many seconds a full-width swipe covers. |
| Settings → Playback | Save positions, resume without a prompt, change the default speed, repeat a video or play the next one. Turning off saved positions clears them. |
| Right-hand time on the timeline | Tap to switch between duration and time remaining. |
| Player options → Playback speed | Use a preset or adjust in 0.05× steps between 0.5× and 4×. The reset button returns to 1×. |
| Settings → Subtitle | Set language, size, color, background and position. Embedded styling can override these choices. |
| Subtitles in the player | Select a track or open a local file. Captions move up to clear the playback controls. With a track available, move captions earlier or later in 0.1-second steps up to 10 seconds. Reset returns to zero. The offset lasts for the current video. |

## Library and playback

Long-press a folder or video to select it in place. Tap other rows to add or remove them. The count shows how many items are selected in the current list. For one item, the top bar offers Play, Details and More. More includes HW/HW+/SW playback, sharing, thumbnail rebuilding, favorites and hiding. The bottom bar offers Select all, Move, Copy, Add to playlist, Rename and Delete. With multiple items selected, Select all and Delete stay available. Library → Playlists lets you create, rename, play and delete playlists or remove individual entries.

Move, Copy, Rename and Delete use Android's storage permissions. Folder changes apply to the directory and its contents, including nested files. Folder moves use the same storage volume. Android may ask you to choose a source or destination directory or confirm changes to another app's media. Rename acts on one selected item at a time. Hidden items can be restored through Settings → List.

Playback follows the order of the current list. The landscape player places a seek bar with a small round thumb above a centered previous, play/pause and next row. Lock is on the left, with screen fit and picture-in-picture on the right. Playback buttons highlight when pressed. While controls are locked, tap the closed padlock at the upper left to unlock. Player menus slide in from the right with a translucent background behind the panel. Audio tracks and subtitles have separate controls. The top chevron expands shortcuts for brightness, playback speed, night mode and the other player tools. Playback also includes frame previews during seeking, brightness, repeat, picture-in-picture on supported devices, and local SRT, VTT, SSA and ASS subtitles. Settings → Audio enables background playback and media controls. Settings → Playback controls resume prompts, default speed and automatic next video.

The [offline playback comparison](docs/mx-player-offline-comparison.md) records what the MX Player 3.6.1 backup revealed about seeking, codecs, subtitles and bookmarks.

## Watch on a TV

Connect your phone and TV to the same trusted home network. Open a local video, tap **Cast to TV**, and allow nearby devices on Android 17 or newer. The refresh button searches again. A TV can appear twice if it supports both protocols.

| Option | How to use it |
| --- | --- |
| Google Cast | Choose the TV marked **Google Cast**. Google Play services must be available on the phone. The TV may need internet access to start the receiver. The panel waits for the session and the first media status. |
| DLNA | Enable network media playback on the TV, then choose the entry marked **DLNA**. The TV needs a UPnP MediaRenderer with AVTransport. Pause, seek and resume support vary by model. |
| Use TV browser | Type the full temporary HTTP address into the TV browser, including the port and path. Press Play if needed. Browser playback uses the TV controls and does not send its position back to the phone. |
| Mirror screen | Open Android’s screen casting settings if supported. The phone plays the video, including its subtitles. The whole screen and notifications may be visible. End mirroring from Android. |

### TV video conversion

Choose a mode at the top of **Cast to TV** before selecting the receiver.

| Mode | Behavior |
| --- | --- |
| Auto (default) | Start with the original file. If Cast or DLNA reports a playback failure, retry once with live conversion. Connection failures and unreachable devices are handled separately. Some TVs give no useful error. |
| Convert | Start conversion immediately when the TV requests the stream. Use this if a receiver silently stops, shows a blank picture or plays without sound. TV browser links in this mode require native HLS support. |
| Original | Always send the original file. This uses less phone power and preserves the source quality. |

Conversion starts near the phone's playback position. Media3 Inspector reads the tracks, the existing NextLib FFmpeg decoders decode them, and Android MediaCodec encodes H.264 up to 1280 × 720 at up to 30 fps with AAC-LC mono or stereo when audio is present. Those limits apply only to converted TV streams. Cast and compatible browsers receive HLS. DLNA receives a continuous MPEG transport stream. The app keeps a short window of segments in memory and leaves the original video intact. Closing the panel cancels conversion and closes the temporary URLs.

Live conversion consumes more battery and can heat the phone. Large files, unsupported source formats, unusual audio tracks or a slow phone encoder can prevent smooth playback. Live streams disable the phone's seek buttons. To jump, stop sharing, seek locally and reconnect. Subtitles and picture effects are not burned into the video. A receiver that cannot play live streams may need screen mirroring. Browser playback uses the original file in Auto mode because a TV browser does not report decoder errors to the phone.

Keep the TV panel open while streaming a file. Tap **Stop sharing** to return to the phone. Closing the panel or leaving Z Player shuts down the local link. For Cast and DLNA, the phone can pause and play when the receiver supports it. Ten-second jumps are available with original files.

### The TV appears but will not play

1. If Cast fails to connect, check the TV’s internet access and try the DLNA entry for the same TV.
2. If the TV connects but cannot reach the phone, check that both devices have private IPv4 addresses on the same subnet. Guest Wi-Fi, isolated clients or a VPN can prevent playback.
3. If the TV requests the video but cannot play it, choose **Convert** or try an MP4 with H.264 video and AAC audio. [Google Cast media support](https://developers.google.com/cast/docs/media) varies by receiver. Direct streaming requires a known file size. If neither mode plays, try screen mirroring.

## Security and offline behavior

- Watching on your phone works offline. `INTERNET` and `ACCESS_NETWORK_STATE` support TV playback. Only the TV panel requests `ACCESS_LOCAL_NETWORK` on Android 17 and newer. The TV panel checks the local Wi-Fi or Ethernet connection. It looks for Google Cast routes and sends a short local search for DLNA media renderers. Choosing a TV or requesting a browser link starts a read-only server for the current video.
- Z Player disables backups and explicitly excludes app data from [cloud backup and device transfers](https://developer.android.com/identity/data/autobackup) on Android 12 and newer. Your media files remain in the locations you selected.
- Use trusted Wi-Fi only. The temporary HTTP stream is unencrypted. Anyone on the same subnet with the random URL can read or save the video until the link closes. Android backup is disabled and the app keeps its outbound cleartext policy disabled.
- Video library permission is requested only when the user asks to scan the library. The system document picker can open a chosen URI without broad video-library access.
- Z Player serves the original or converted video over the home network. Media parsing and decoding rely on Android, Media3 and FFmpeg. A malformed file or platform codec defect can still cause a crash or expose a platform vulnerability.
- SW bundles FFmpeg through NextLib for ARM64, ARMv7, x86 and x86-64. Video decoders include H.264, HEVC, VP8, VP9, MPEG-2 and AV1 (dav1d). Media3 must also recognize the container. Native libraries for four Android architectures account for the larger universal APK. [Decoder sources and licenses](app/src/main/assets/third-party/NOTICE.md)

These measures reduce exposure. They cannot guarantee that every video is virus-free or that the app has no bugs. Android 15 emulator checks covered upgrading the optimized 0.2.2 installation, gesture assignments, playlist playback, and file changes on synthetic media. Directory tests included a nested subtitle file. Physical devices and other formats can use different codecs.

## Streaming tests

Run `./gradlew :app:testDebugUnitTest` to exercise [the DLNA client](app/src/test/java/com/zplayer/offline/media/cast/DlnaRendererTest.kt) against a simulated receiver on the same machine. These tests cover device description parsing, playback commands, metadata fallback, ownership changes and rejecting control addresses belonging to a different host. They require no physical TV. The same task checks the retry policy, live segment window, transport and audio headers, queue behavior and camera frame detection.

For a physical TV, start a short local MP4 on the phone and select the TV. Confirm it plays, pause and resume, seek both ways, then stop sharing. Check Google Cast and DLNA separately when the TV supports both. If the receiver fails, note the message and whether the same file opens through **Use TV browser**.

## Optimized APK playback checks

The 0.7.0 optimized APK updated 0.6.0 on an Android 15 ARM64 emulator. All 14 unit tests passed and both lint reports were clean. On the installed APK, a simulated DLNA renderer rejected the original MPEG-2/AC-3 MKV with UPnP error 714. Auto retried with H.264/AAC, the simulated TV received the converted stream and Stop sharing ended playback. An independent decoder read all 588 video frames and the stereo audio. A 1080p60 10-bit HEVC recording also converted to a 720p30 H.264/AAC stream through the browser link. A direct MP4 range matched the source bytes. Physical receivers and Google Cast still need testing.

The variable-frame-rate sample alternates between 30 and 60 fps. In the measured playback windows, the old APK requested 46.67 Hz and 30 Hz. With Steady refresh rate, the new APK requested 60 Hz. Its decoder reported 439 rendered frames and zero dropped on this sample. A separate 60 fps sample showed 536 rendered and 7 dropped in one run, then 1,269 rendered and 9 dropped in a longer run. These measurements cover this emulator and the generated samples only.

The player checks covered long-pressing Next, loop one, wrapping the queue in both directions, shuffle, retracing with Previous and showing the timeline while swiping with controls hidden.

The optimized 0.6.0 APK upgraded 0.5.1 on an Android 15 ARM64 emulator. The browser streaming test compared an 8,311,269-byte MP4 and four byte ranges with the original, verified HEAD and OPTIONS, rejected invalid links and ranges, and confirmed that Stop sharing shut down the server. Five DLNA tests passed with a simulated receiver. The emulator lacked Google Play services, and neither Google Cast nor DLNA has been verified with a physical TV.

HW+ and SW displayed moving frames. One earlier emulator run captured a black HW+ frame. Repeat checks of both versions and the final APK rendered correctly. With Light shading, the center of a paused frame was identical with the controls on and off. Other checks covered lock, remaining time, a 1.05× speed adjustment and a one-second subtitle offset. Captions moved above the controls when they appeared.

The optimized 0.5.1 APK upgraded 0.5.0 on Android 15 and Android 17 ARM64 emulators. Both played a 75-second H.264/AAC clip. On Android 15, HW and HW+ used the Android decoder. On Android 17, the emulator denied the decoder access to a shared buffer. Z Player automatically switched to FFmpeg, stayed paused at 00:13 when retrying the decoder and offered to resume at 00:13 after reopening. The saved HW+ preference survived the switch. These results cover emulators only.

Android 17 checks also covered manual and automatic picture-in-picture, denying and granting local network access, seeking through the TV browser link, rejecting an invalid link and stopping sharing. Google Cast still needs a check with a physical receiver.

The optimized 0.5.0 build was tested on an Android 15 ARM64 emulator with a three-minute H.264/AAC video. Checks covered updating 0.4.0, editing and restoring the toolbar, reopening the app with labels hidden, selecting 4× speed, and changing the double-tap jump to 30 seconds. A paused double-tap moved playback from 00:02 to 00:32.

The TV browser test compared the full response and four byte ranges with the original 11,789,640-byte file. An invalid link, unsupported method and out-of-bounds range were rejected. Stop sharing, Back and leaving the app closed the listener. The emulator had no Google Play services or physical receiver. To check Google Cast on a phone, choose a named TV, confirm it starts at the current position, pause and jump in both directions, then stop sharing and check the phone position.

The 0.4.0 universal APK was installed on an Android 15 ARM64 emulator. The emulator reported no platform MPEG-2 video or AC-3 audio decoder. SW displayed moving frames from a local MPEG-2/AC-3 clip. On a separate H.264 clip, HW and HW+ selected Android’s decoder and SW selected FFmpeg.

Android’s media session reported all seven hold speeds from 0.5× to 4× and returned to the selected 1.25× on release. In that earlier build, holding Next displayed its tooltip and kept the current video selected. Android recorded a 1 ms touch vibration request. A regular tap advanced the queue, and locking the controls suppressed the speed gesture.
