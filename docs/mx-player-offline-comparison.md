# Offline playback in MX Player 3.6.1 and Z Player 0.3.2

## What the backup contains

The supplied Zapya archive contains five APKs. Android's compiled manifest identifies the base as `com.mxtech.videoplayer.ad`, version 3.6.1, build 2001003581. The base holds ten DEX files. The other APKs supply ARM64 libraries, xxhdpi resources and a separate playback licensing module. The archive was inspected locally using the Android SDK's `aapt` and `dexdump`.

Archive SHA-256: `f783cce55940d3a7e3ba17646ca9a8448ded0c6d948c2daaa73eaee64d115ee2`.

| Offline feature | Evidence in the MX backup | Z Player |
| --- | --- | --- |
| Seeking | The compiled player preferences include `fast_seek` and `seek_previews`. In `classes2.dex`, `FFPlayer._seekTo(int, int)` is declared native. The declaration alone does not identify MX's keyframe policy. | Swipes, double-taps and timeline jumps can use a nearby sync point. The user can switch to precise seeking. Saved positions, bookmarks and A–B repeat still request the specified timestamp. |
| Decoder coverage | The ARM64 split carries `libffmpeg.mx.so` (11,576,488 bytes) and `libmxmcdec.21.so`. Decoder preferences include hardware fallback controls. | Media3 uses the Android codecs available on each device. HW prefers hardware, HW+ uses the default order and SW prefers installed software codecs. The decoder panel reports the selected codec. Two phones can therefore handle the same file differently. |
| Subtitles and audio timing | The package includes `libmxass.so`, `libfribidi.so` and `libft2.mx.so`, plus separate `audio_sync_bar` and `subtitle_sync_bar` layouts. | Z Player offers embedded track selection and local SRT, VTT, SSA and ASS files. Per-track timing offsets are a remaining gap, especially for external subtitles that consistently appear early or late. |
| Bookmarks | Compiled layouts include a bookmark menu, individual rows, a rename dialog and seek-bar markers. | The right-side Bookmarks menu saves multiple timestamps per video. Users can jump to a saved moment or remove it. Named bookmarks and timeline markers are possible follow-ups. |

## Why some ten-second skips hesitate

Compressed video commonly has independently decodable keyframes followed by frames that depend on earlier ones. To display an exact target frame, a player may need to decode forward from the preceding keyframe. The time this takes depends on the file, storage and decoder. Android Media3 supports tolerances so a player can trade some precision for faster seeking. [Media3 troubleshooting](https://developer.android.com/media/media3/exoplayer/troubleshooting#why-is-seeking-in-my-video-slow) · [SeekParameters](https://developer.android.com/reference/androidx/media3/exoplayer/SeekParameters)

Z Player previously used the same flag to show the Pause icon and to tell whether frames were advancing. A seek could briefly change the button to Play while playback was still requested. Version 0.3.2 keeps Pause available while the decoder catches up. A longer wait displays a buffering indicator. A paused video stays paused when seeking.

Fast seeking lets a manual jump land up to one second either side of its target. The tolerance narrows for short jumps and near the ends of the file. Turning fast seeking off requests the exact target. Quick swipes show the time immediately. Holding a drag enables thumbnail decoding on Android 8.1 and later when previews are switched on.

## Android playback checks

An Android 15 ARM64 emulator upgraded from Z Player 0.3.1 to the optimized 0.3.2 APK. A 66-second local H.264 test clip had a keyframe every eight seconds. With fast seeking on, a paused double-tap moved from 00:02 to 00:11. With precise seeking on, a paused double-tap moved from 00:26 to 00:36. The timestamp stayed visible with previews off. Two bookmarks survived a restart, and jumping to or removing one worked independently of the other.

A separate local provider delayed file reads during a seek to 03:27. The player displayed its buffering indicator and kept Pause available. Pressing Pause during the stall kept the clock stopped after reads resumed. Pressing Play then advanced the video. These checks cover control behavior on the emulator. Measuring seek latency on a phone requires the device and the particular file.

## Where to focus next

Subtitle delay adjustment would help with a common local-file problem and fits the existing subtitle panel. For codec work, the most informative comparison is a specific file that fails or stutters on the target phone. Record its video and audio formats, the codec Z Player reports, and the behavior in each player at the same timestamp. Package size and library names alone cannot measure that difference.
