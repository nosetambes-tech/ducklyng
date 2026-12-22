package com.ducklyng.keyboard

import android.content.Context

/** Ajustes del teclado. Los lee el servicio del teclado y los edita SettingsActivity (mismo proceso). */
object Prefs {
    private const val FILE = "keyboard_prefs"
    const val VIBRATE = "vibrate"
    const val AUTO_CAP = "auto_cap"
    const val PREVIEW = "preview"
    const val DOUBLE_SPACE = "double_space"
    const val CLIP_HISTORY = "clip_history"
    private const val HEIGHT = "height"

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun get(c: Context, key: String): Boolean = sp(c).getBoolean(key, true)

    fun set(c: Context, key: String, value: Boolean) {
        sp(c).edit().putBoolean(key, value).apply()
    }

    /** 0 = bajo, 1 = normal, 2 = alto */
    fun heightLevel(c: Context): Int = sp(c).getInt(HEIGHT, 1).coerceIn(0, 2)

    fun setHeightLevel(c: Context, level: Int) {
        sp(c).edit().putInt(HEIGHT, level.coerceIn(0, 2)).apply()
    }
}
