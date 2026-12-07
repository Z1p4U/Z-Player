package com.zplayer.offline.media

enum class DecoderMode(
    val title: String,
    val description: String,
) {
    HW("HW", "Prioritize hardware-accelerated codecs"),
    HW_PLUS("HW+", "Use Android's preferred decoder order"),
    SOFTWARE("Software", "Prefer available software codecs; fall back if needed"),
}
