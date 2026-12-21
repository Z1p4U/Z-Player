package com.zplayer.offline.ui.screens.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.compose.runtime.mutableStateOf
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.zplayer.offline.media.LocalOptions
import android.graphics.Color as AndroidColor

@Composable
internal fun ControlShading(visible: Boolean) {
    val level = LocalOptions.current.shading
    if (level == "Off") return
    val edges = remember(level) {
        val opacity = when (level) {
            "Strong" -> .84f
            "Balanced" -> .67f
            else -> .48f
        }
        Brush.verticalGradient(
            0f to Color.Black.copy(alpha = opacity),
            .11f to Color.Black.copy(alpha = opacity * .52f),
            .27f to Color.Transparent,
            .62f to Color.Transparent,
            .82f to Color.Black.copy(alpha = opacity * .62f),
            1f to Color.Black.copy(alpha = opacity)
        )
    }
    AnimatedVisibility(visible, enter = fadeIn(tween(125)), exit = fadeOut(tween(170))) {
        Box(Modifier.fillMaxSize().background(edges))
    }
}

internal fun trackLanguage(name: String): String? = when (name) {
    "English" -> "en"
    "Burmese" -> "my"
    "Japanese" -> "ja"
    "Chinese" -> "zh"
    "Korean" -> "ko"
    "System" -> java.util.Locale.getDefault().language
    else -> null
}

// Keep view and subtitle updates independent from the timeline's clock.
@Composable
@androidx.annotation.OptIn(UnstableApi::class)
internal fun PlayerVideo(player: ExoPlayer, resize: Int, scale: Float, keepAwake: Boolean, pip: PlayerPip,
    controlsHeight: Int, matchCadence: Boolean) {
    val options = LocalOptions.current
    val captions = remember(options.subtitleColor, options.subtitleBackground) {
        val text = when (options.subtitleColor) {
            "Yellow" -> AndroidColor.YELLOW
            "Green" -> AndroidColor.GREEN
            "Cyan" -> AndroidColor.CYAN
            else -> AndroidColor.WHITE
        }
        val background = when (options.subtitleBackground) {
            "Black" -> AndroidColor.BLACK
            "Translucent" -> 0x99000000.toInt()
            else -> AndroidColor.TRANSPARENT
        }
        CaptionStyleCompat(text, background, AndroidColor.TRANSPARENT, CaptionStyleCompat.EDGE_TYPE_OUTLINE,
            AndroidColor.BLACK, null)
    }
    val surface = remember { mutableStateOf<android.view.SurfaceView?>(null) }
    if (android.os.Build.VERSION.SDK_INT >= 30 && options.steadyRefresh) {
        surface.value?.let { CameraRefresh(player, it, matchCadence) }
    }
    AndroidView(modifier = Modifier.fillMaxSize(), factory = { context ->
        PlayerView(context).apply {
            useController = false
            setShutterBackgroundColor(AndroidColor.BLACK)
            surface.value = videoSurfaceView as? android.view.SurfaceView
            pip.attach(videoSurfaceView ?: this)
            subtitleView?.apply {
                setApplyEmbeddedStyles(options.embeddedStyles)
                setFractionalTextSize(when (options.subtitleSize) {
                    "Small" -> .04f
                    "Large" -> .075f
                    "Extra large" -> .09f
                    else -> .0533f
                }, true)
                setBottomPaddingFraction(when (options.subtitlePosition) {
                    "Low" -> .035f
                    "Raised" -> .20f
                    else -> .08f
                })
                setStyle(captions)
            }
        }
    }, update = { view ->
        if (view.player !== player) view.player = player
        if (view.resizeMode != resize) view.resizeMode = resize
        if (view.keepScreenOn != keepAwake) view.keepScreenOn = keepAwake
        view.subtitleView?.let { captionsView ->
            if (captionsView.paddingBottom != controlsHeight) captionsView.setPadding(0, 0, 0, controlsHeight)
        }
        val frame = view.findViewById<AspectRatioFrameLayout>(androidx.media3.ui.R.id.exo_content_frame)
        if (frame.scaleX != scale) {
            frame.scaleX = scale
            frame.scaleY = scale
        }
    })
}
