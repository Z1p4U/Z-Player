package com.zplayer.offline.media

import android.content.Context

class PlayerPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("z_player_preferences", Context.MODE_PRIVATE)

    fun isDarkTheme(): Boolean = preferences.getBoolean(KEY_DARK_THEME, true)

    fun setDarkTheme(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_DARK_THEME, enabled).apply()
    }

    fun decoderMode(): DecoderMode = runCatching {
        DecoderMode.valueOf(preferences.getString(KEY_DECODER_MODE, null) ?: DecoderMode.HW_PLUS.name)
    }.getOrDefault(DecoderMode.HW_PLUS)

    fun setDecoderMode(mode: DecoderMode) {
        preferences.edit().putString(KEY_DECODER_MODE, mode.name).apply()
    }

    fun rememberPosition(): Boolean = preferences.getBoolean(KEY_REMEMBER_POSITION, true)

    fun setRememberPosition(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_REMEMBER_POSITION, enabled).apply()
    }

    private companion object {
        const val KEY_DARK_THEME = "dark_theme"
        const val KEY_DECODER_MODE = "decoder_mode"
        const val KEY_REMEMBER_POSITION = "remember_position"
    }
}
