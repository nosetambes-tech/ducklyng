package com.ducklyng.keyboard

import android.content.Context
import android.content.res.Configuration
import android.util.TypedValue

data class Palette(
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
    val shadow: Int,
) {
    companion object {
        private val DARK = Palette(
            bg = 0xFF0E0F13.toInt(),
            key = 0xFF1C1E26.toInt(),
            fnKey = 0xFF14161C.toInt(),
            pressed = 0xFF2D3040.toInt(),
            accent = 0xFFF2C14E.toInt(),
            onAccent = 0xFF1B1405.toInt(),
            text = 0xFFF0EDE6.toInt(),
            hint = 0xFF6E7384.toInt(),
            chip = 0xFF14161C.toInt(),
            popup = 0xFF262935.toInt(),
            shadow = 0xFF050507.toInt(),
        )
        private val LIGHT = Palette(
            bg = 0xFFEEEAE2.toInt(),
            key = 0xFFFFFFFF.toInt(),
            fnKey = 0xFFE0DBCF.toInt(),
            pressed = 0xFFEADFC0.toInt(),
            accent = 0xFFE0AE3E.toInt(),
            onAccent = 0xFF1B1405.toInt(),
            text = 0xFF17181C.toInt(),
            hint = 0xFF8D8979.toInt(),
            chip = 0xFFE0DBCF.toInt(),
            popup = 0xFFFFFFFF.toInt(),
            shadow = 0xFFC9C3B3.toInt(),
        )

        /** Colores de acento a elegir: nombre y color. */
        val ACCENTS: List<Pair<String, Int>> = listOf(
            "Dorado" to 0xFFF2C14E.toInt(),
            "Azul" to 0xFF5AA9FF.toInt(),
            "Verde" to 0xFF4CD08A.toInt(),
            "Menta" to 0xFF3FD0C9.toInt(),
            "Rosa" to 0xFFFF6FA8.toInt(),
            "Morado" to 0xFFA98BFF.toInt(),
            "Rojo" to 0xFFFF6B6B.toInt(),
            "Naranja" to 0xFFFF9248.toInt(),
        )

        fun isDark(context: Context): Boolean = when (Prefs.themeMode(context)) {
            1 -> true
            2 -> false
            else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }

        /** Cambia cuando cambia el modo o el acento: sirve para saber si hay que reconstruir las vistas. */
        fun themeKey(context: Context): Int =
            (if (isDark(context)) 1 else 0) + 2 * Prefs.accentIndex(context)

        fun of(context: Context): Palette {
            val base = if (isDark(context)) DARK else LIGHT
            val accent = ACCENTS[Prefs.accentIndex(context)].second
            val lum = (0.299 * ((accent shr 16) and 0xFF) + 0.587 * ((accent shr 8) and 0xFF) +
                0.114 * (accent and 0xFF)) / 255.0
            val onAccent = if (lum > 0.55) 0xFF15110A.toInt() else 0xFFFFFFFF.toInt()
            return base.copy(accent = accent, onAccent = onAccent)
        }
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
