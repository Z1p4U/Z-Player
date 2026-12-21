package com.zplayer.offline.media

import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import kotlin.math.abs

/** Apply the user's keyframe tolerance only to this manual jump. */
@androidx.annotation.OptIn(UnstableApi::class)
internal fun ExoPlayer.seekFromControls(positionMs: Long, fast: Boolean) {
    val length = duration
    if (!isCurrentMediaItemSeekable || length <= 0L) return
    val target = positionMs.coerceIn(0L, length)
    val distance = abs(target - currentPosition.coerceIn(0L, length))
    val toleranceMs = if (fast) minOf(1_000L, distance / 2, target, length - target) else 0L
    val previous = seekParameters
    val toleranceUs = toleranceMs * 1_000L
    setSeekParameters(if (toleranceMs == 0L) SeekParameters.EXACT else SeekParameters(toleranceUs, toleranceUs))
    try {
        seekTo(target)
    } finally {
        setSeekParameters(previous)
    }
}
