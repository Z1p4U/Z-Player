package com.zplayer.offline.ui.screens.settings

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.zplayer.offline.media.LocalOptions

@Composable
internal fun VideoPlayerSettingsScreen() {
    val options = LocalOptions.current
    SettingsDetailColumn {
        SettingsHeading("Controls")
        ChoiceSetting("Control shading", options.shading, listOf("Off", "Light", "Balanced", "Strong")) { options.shading = it }
        ChoiceSetting("Hide controls after", options.controlsDelay, listOf("2 s", "4 s", "6 s", "10 s", "Never")) { options.controlsDelay = it }
        ToggleSetting("Show video title", options.showPlayerTitle) { options.showPlayerTitle = it }
        ToggleSetting("Show shortcut labels", options.shortcutLabels) { options.shortcutLabels = it }
        ToggleSetting("Show remaining time", options.showRemaining) { options.showRemaining = it }
        SettingsHeading("Gestures")
        ToggleSetting("Swipe and double-tap gestures", options.gestures) { options.gestures = it }
        if (options.gestures) {
            ChoiceSetting("Double-tap jump", options.doubleTapJump, listOf("5 s", "10 s", "15 s", "30 s", "60 s")) { options.doubleTapJump = it }
            ChoiceSetting("Full-width swipe", options.swipeRange, listOf("15 s", "30 s", "60 s", "120 s", "300 s")) { options.swipeRange = it }
            ChoiceSetting("Hold speed", options.holdSpeed, listOf("1.5×", "2×", "3×", "4×")) { options.holdSpeed = it }
            ChoiceSetting("Left vertical swipe", options.leftSwipe, listOf("Volume", "Brightness")) { options.leftSwipe = it }
            ChoiceSetting("Right vertical swipe", options.rightSwipe, listOf("Volume", "Brightness")) { options.rightSwipe = it }
        }
        ToggleSetting("Fast seeking", options.fastSeeking, "Jump to a nearby keyframe for faster playback.") { options.fastSeeking = it }
        ToggleSetting("Show seek thumbnails", options.seekPreviews) { options.seekPreviews = it }
        SettingsHeading("Display")
        ChoiceSetting("Screen fit", options.fit, listOf("Fit", "Fill", "Zoom")) { options.fit = it }
        ToggleSetting("Keep screen on during playback", options.keepAwake) { options.keepAwake = it }
        if (Build.VERSION.SDK_INT >= 31 &&
            LocalContext.current.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            ToggleSetting("Picture-in-picture when going Home", options.autoPictureInPicture) { options.autoPictureInPicture = it }
        }
        SettingsInfo("Shortcuts", "Expand the player toolbar and choose Customize to add or reorder controls.")
    }
}
