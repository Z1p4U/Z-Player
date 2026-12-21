package com.zplayer.offline.ui.screens.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.util.Rational
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember

/** Keep PiP metadata current even while the controls are hidden. */
internal class PlayerPip(private val activity: Activity) {
    val supported = activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    private var surface: View? = null
    private var automatic = false
    private val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> update() }

    fun attach(view: View) {
        if (!supported || surface === view) return
        surface?.removeOnLayoutChangeListener(listener)
        surface = view
        view.addOnLayoutChangeListener(listener)
        update()
    }

    private fun params(): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
        val rect = Rect()
        val video = surface
        if (video != null && video.getGlobalVisibleRect(rect) && !rect.isEmpty) {
            val aspect = (video.width.toFloat() / video.height).coerceIn(.43f, 2.38f)
            builder.setAspectRatio(Rational((aspect * 1000).toInt(), 1000))
                .setSourceRectHint(rect)
        }
        if (Build.VERSION.SDK_INT >= 31) {
            if (automatic) builder.setAutoEnterEnabled(true) else builder.setAutoEnterEnabled(false)
        }
        return builder.build()
    }

    private fun update() {
        if (supported && !activity.isFinishing && !activity.isDestroyed) {
            try {
                activity.setPictureInPictureParams(params())
            } catch (_: IllegalStateException) {
                // The activity can be leaving the screen during a layout callback.
            } catch (_: IllegalArgumentException) {
                // Some devices impose a stricter aspect-ratio limit.
            }
        }
    }

    fun setAutomatic(enabled: Boolean) {
        if (automatic == enabled) return
        automatic = enabled
        update()
    }

    fun enter(): Boolean = runCatching { activity.enterPictureInPictureMode(params()) }.getOrDefault(false)

    fun dispose() {
        surface?.removeOnLayoutChangeListener(listener)
        surface = null
        setAutomatic(false)
    }
}

@Composable
internal fun rememberPlayerPip(activity: Activity, automatic: Boolean): PlayerPip {
    val pip = remember(activity) { PlayerPip(activity) }
    DisposableEffect(pip) { onDispose { pip.dispose() } }
    LaunchedEffect(pip, automatic) { pip.setAutomatic(automatic) }
    return pip
}
