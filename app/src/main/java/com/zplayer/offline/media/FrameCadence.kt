package com.zplayer.offline.media

/**
 * Some phone recordings switch between 30 and 60 fps. Their average (e.g. 45 fps)
 * isn't a good refresh rate. Keep the fastest sustained cadence, ignoring seeks and jitter.
 * Called on the playback thread, without allocating per frame.
 */
internal class FrameCadence {
    private var previous = Long.MIN_VALUE
    private var first = 0L
    private var count = 0
    private var best = 0f

    fun sample(timeUs: Long): Float {
        val delta = timeUs - previous
        previous = timeUs
        if (delta !in 7_000L..22_000L) {
            first = timeUs
            count = 0
            return 0f
        }
        if (++count < 12) return 0f
        val measured = 12_000_000f / (timeUs - first)
        first = timeUs
        count = 0
        val rate = when (measured) {
            in 48.5f..51.5f -> 50f
            in 58f..62f -> if (measured in 59.90f..59.97f) 59.94f else 60f
            in 88f..92f -> 90f
            in 98f..102f -> 100f
            in 117f..123f -> if (measured in 119.8f..119.95f) 119.88f else 120f
            else -> return 0f
        }
        if (rate <= best + 1f) return 0f
        best = rate
        return rate
    }
}
