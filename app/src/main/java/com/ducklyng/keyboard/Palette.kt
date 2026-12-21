package com.ducklyng.keyboard

import android.content.Context
import android.content.res.Configuration
import android.util.TypedValue

class Palette(
    val bg: Int,
    val key: Int,
    val fnKey: Int,
    val pressed: Int,
    val accent: Int,
    val onAccent: Int,
    val text: Int,
    val hint: Int,
    val chip: Int,
    val popup: Int,
) {
    companion object {
        private val DARK = Palette(
            bg = 0xFF14161D.toInt(),
            key = 0xFF2A2E3B.toInt(),
            fnKey = 0xFF1E212B.toInt(),
            pressed = 0xFF454B5F.toInt(),
            accent = 0xFFFFC83D.toInt(),
            onAccent = 0xFF402D00.toInt(),
            text = 0xFFEDE8DC.toInt(),
            hint = 0xFF8D93A5.toInt(),
            chip = 0xFF1E212B.toInt(),
            popup = 0xFF333848.toInt(),
        )
        private val LIGHT = Palette(
            bg = 0xFFE6E0D2.toInt(),
            key = 0xFFFFFFFF.toInt(),
            fnKey = 0xFFCFC8B6.toInt(),
            pressed = 0xFFF3DFA0.toInt(),
            accent = 0xFFFFC83D.toInt(),
            onAccent = 0xFF402D00.toInt(),
            text = 0xFF1F1B13.toInt(),
            hint = 0xFF7C7566.toInt(),
            chip = 0xFFD9D2C0.toInt(),
            popup = 0xFFFFFFFF.toInt(),
        )

        fun isDark(context: Context): Boolean =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES

        fun of(context: Context): Palette = if (isDark(context)) DARK else LIGHT
    }
}

/** Medidas del teclado (en dp / px), compartidas por el teclado y el panel de emojis. */
object Dims {
    const val STRIP_DP = 52f

    fun density(c: Context) = c.resources.displayMetrics.density

    fun dp(c: Context, v: Float) = v * density(c)

    fun sp(c: Context, v: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, c.resources.displayMetrics)

    fun rowDp(c: Context): Float {
        var base = when (Prefs.heightLevel(c)) {
            0 -> 46f
            2 -> 58f
            else -> 52f
        }
        if (c.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) base *= 0.8f
        return base
    }

    fun rowPx(c: Context) = dp(c, rowDp(c))

    fun totalPx(c: Context): Int = ((STRIP_DP + 4 * rowDp(c) + 8f) * density(c)).toInt()
}
