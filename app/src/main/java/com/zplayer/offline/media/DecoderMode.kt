package com.zplayer.offline.media

enum class DecoderMode(
    val title: String,
    val description: String,
) {
    HW("HW", "Prioritize hardware-accelerated codecs"),
    HW_PLUS("HW+", "Use Android's preferred decoder order"),
    SOFTWARE("Software", "Use bundled FFmpeg decoders for supported video and audio"),
}
