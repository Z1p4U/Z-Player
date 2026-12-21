package com.zplayer.offline.ui.screens.player

import android.os.Build
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.video.VideoFrameMetadataListener
import com.zplayer.offline.media.FrameCadence

/** Keep Media3's normal rate matching for films, PiP, pause and speed changes. */
@RequiresApi(Build.VERSION_CODES.R)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun CameraRefresh(player: ExoPlayer, view: SurfaceView, active: Boolean) {
    var rate by remember(player) { mutableFloatStateOf(0f) }
    DisposableEffect(player) {
        val cadence = FrameCadence()
        val listener = VideoFrameMetadataListener { time, _, _, _ ->
            val detected = cadence.sample(time)
            if (detected > 0f) rate = detected
        }
        player.setVideoFrameMetadataListener(listener)
        onDispose { player.clearVideoFrameMetadataListener(listener) }
    }
    if (active && rate > 0f) DisposableEffect(player, view, rate) {
        // A hint to Android, never a forced display mode or a change to video timestamps.
        val holder = view.holder
        val preferred = rate
        fun hint(value: Float) {
            val surface = holder.surface
            if (!surface.isValid) return
            try {
                surface.setFrameRate(value, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE)
            } catch (_: IllegalStateException) {
                // The surface was destroyed during a rotation or background transition.
            }
        }
        val callback = object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) = hint(preferred)
            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
            override fun surfaceDestroyed(holder: SurfaceHolder) = Unit
        }
        player.setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF)
        holder.addCallback(callback)
        hint(preferred)
        onDispose {
            holder.removeCallback(callback)
            hint(0f)
            player.setVideoChangeFrameRateStrategy(C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_ONLY_IF_SEAMLESS)
        }
    }
}
