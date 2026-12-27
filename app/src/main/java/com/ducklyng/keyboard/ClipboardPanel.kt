package com.ducklyng.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Panel del portapapeles: arriba la barra de acciones (cursor, deshacer, cortar, copiar, pegar,
 * seleccionar todo, cerrar), en medio lo que copiaste en tarjetas de dos columnas (📌 para fijar,
 * toque para insertar, mantener para quitar) y abajo ABC, barra de espacio y borrar.
 */
class ClipboardPanel(context: Context, private val callbacks: Callbacks) : LinearLayout(context) {

    interface Callbacks {
        fun onPick(text: String)
        fun onBack()

        /** Acción de la barra: uno de los [Codes] (cursor, deshacer, copiar, espacio, borrar...). */
        fun onAction(code: Int)
    }

    private val palette = Palette.of(context)
    private val list = LinearLayout(context).apply { orientation = VERTICAL }
    private val scroll = ScrollView(context)

    init {
        orientation = VERTICAL
        setBackgroundColor(palette.bg)

        // ---- barra superior
        val bar = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4f), 0, dp(4f), 0)
        }
        val actions = listOf(
            Icon.UP to Codes.CURSOR_UP,
            Icon.DOWN to Codes.CURSOR_DOWN,
            Icon.LEFT to Codes.CURSOR_LEFT,
            Icon.RIGHT to Codes.CURSOR_RIGHT,
            Icon.UNDO to Codes.UNDO,
            Icon.CUT to Codes.CUT,
            Icon.COPY to Codes.COPY,
            Icon.PASTE to Codes.PASTE,
            Icon.SELECT_ALL to Codes.SELECT_ALL,
            Icon.CLOSE to 0,
        )
        for ((icon, code) in actions) {
            val repeat = code == Codes.CURSOR_UP || code == Codes.CURSOR_DOWN ||
                code == Codes.CURSOR_LEFT || code == Codes.CURSOR_RIGHT
            val v = IconView(context, icon, palette, repeat, pill = false) {
                if (code == 0) callbacks.onBack() else callbacks.onAction(code)
            }
            bar.addView(v, LayoutParams(0, dp(44f), 1f))
        }
        addView(bar, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46f)))

        // ---- tarjetas
        scroll.addView(list, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // ---- fila de abajo
        val bottom = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6f), dp(4f), dp(6f), dp(6f))
        }
        bottom.addView(
            TextView(context).apply {
                text = "ABC"
                gravity = Gravity.CENTER
                textSize = 15f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(palette.text)
                background = pill(palette.key, 22f)
                setOnClickListener { callbacks.onBack() }
            },
            LayoutParams(dp(76f), dp(44f)),
        )
        val space = View(context).apply {
            background = pill(palette.key, 14f)
            setOnClickListener { callbacks.onAction(Codes.SPACE) }
        }
        bottom.addView(space, LayoutParams(0, dp(44f), 1f).apply { setMargins(dp(8f), 0, dp(8f), 0) })
        bottom.addView(
            IconView(context, Icon.BACKSPACE, palette, repeat = true, pill = true) {
                callbacks.onAction(Codes.DELETE)
            },
            LayoutParams(dp(76f), dp(44f)),
        )
        addView(bottom, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54f)))

        refresh()
    }

    private fun dp(v: Float) = Dims.dp(context, v).toInt()

    private fun pill(color: Int, radiusDp: Float) = GradientDrawable().apply {
        cornerRadius = Dims.dp(context, radiusDp)
        setColor(color)
    }

    /** Vuelve a leer el historial; se llama cada vez que se muestra el panel. */
    fun refresh() {
        list.removeAllViews()
        scroll.scrollTo(0, 0)

        if (!Prefs.get(context, Prefs.CLIP_HISTORY)) {
            list.addView(message("El historial del portapapeles está apagado. Puedes encenderlo en los ajustes de Tecladito."))
            return
        }
        val items = ClipHistory.all(context)
        if (items.isEmpty()) {
            list.addView(message("Aún no hay nada. Lo que copies mientras uses este teclado aparecerá aquí."))
            return
        }
        for (pair in items.chunked(2)) {
            val row = LinearLayout(context).apply { orientation = HORIZONTAL }
            for ((i, item) in pair.withIndex()) {
                row.addView(card(item.first, item.second), cardParams(i == 0))
            }
            if (pair.size == 1) row.addView(View(context), cardParams(false))
            list.addView(row, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun cardParams(first: Boolean) =
        LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(if (first) dp(6f) else dp(3f), dp(3f), if (first) dp(3f) else dp(6f), dp(3f))
        }

    private fun message(t: String) = TextView(context).apply {
        text = t
        textSize = 14f
        gravity = Gravity.CENTER
        setTextColor(palette.hint)
        setPadding(dp(28f), dp(30f), dp(28f), dp(12f))
    }

    private fun card(item: String, pinned: Boolean): LinearLayout {
        val card = LinearLayout(context).apply {
            background = pill(palette.key, 14f)
            minimumHeight = dp(58f)
        }
        card.addView(
            IconView(context, if (pinned) Icon.PIN_ON else Icon.PIN_OFF, palette, repeat = false, pill = false) {
                ClipHistory.setPinned(context, item, !pinned)
                refresh()
            },
            LayoutParams(dp(38f), dp(38f)),
        )
        card.addView(
            TextView(context).apply {
                text = item
                textSize = 14f
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(palette.text)
                setPadding(0, dp(10f), dp(10f), dp(10f))
            },
            LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        card.setOnClickListener { callbacks.onPick(item) }
        card.setOnLongClickListener {
            ClipHistory.remove(context, item)
            Toast.makeText(context, "Quitado del portapapeles", Toast.LENGTH_SHORT).show()
            refresh()
            true
        }
        return card
    }

    enum class Icon {
        UP, DOWN, LEFT, RIGHT, UNDO, CUT, COPY, PASTE, SELECT_ALL, CLOSE, BACKSPACE, PIN_ON, PIN_OFF
    }

    /** Botón con ícono de línea; con [repeat] se repite al mantenerlo pulsado. */
    @SuppressLint("ViewConstructor", "ClickableViewAccessibility")
    private class IconView(
        context: Context,
        private val icon: Icon,
        private val p: Palette,
        private val repeat: Boolean,
        private val pill: Boolean,
        private val onFire: () -> Unit,
    ) : View(context) {

        private val handler = Handler(Looper.getMainLooper())
        private var down = false
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 1.8f
        }
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val tick = object : Runnable {
            override fun run() {
                onFire()
                handler.postDelayed(this, 55)
            }
        }

        override fun onDetachedFromWindow() {
            handler.removeCallbacks(tick)
            super.onDetachedFromWindow()
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    down = true
                    invalidate()
                    performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                    if (repeat) {
                        onFire()
                        handler.postDelayed(tick, 400)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(tick)
                    val inside = e.x >= 0 && e.x <= width && e.y >= 0 && e.y <= height
                    if (down && !repeat && inside) onFire()
                    down = false
                    invalidate()
                }
                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(tick)
                    down = false
                    invalidate()
                }
            }
            return true
        }

        override fun onDraw(c: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val d = resources.displayMetrics.density
            if (pill) {
                fill.color = if (down) p.pressed else p.key
                c.drawRoundRect(0f, 0f, w, h, h / 2, h / 2, fill)
            } else if (down) {
                fill.color = p.pressed
                c.drawCircle(w / 2, h / 2, minOf(w, h) / 2, fill)
            }
            val bg = if (pill) (if (down) p.pressed else p.key) else (if (down) p.pressed else p.bg)
            c.save()
            c.translate(w / 2, h / 2)
            c.scale(d, d)
            stroke.color = p.text
            when (icon) {
                Icon.UP -> chevron(c, Path().apply { moveTo(-6.5f, 3f); lineTo(0f, -3f); lineTo(6.5f, 3f) })
                Icon.DOWN -> chevron(c, Path().apply { moveTo(-6.5f, -3f); lineTo(0f, 3f); lineTo(6.5f, -3f) })
                Icon.LEFT -> chevron(c, Path().apply { moveTo(3f, -6.5f); lineTo(-3f, 0f); lineTo(3f, 6.5f) })
                Icon.RIGHT -> chevron(c, Path().apply { moveTo(-3f, -6.5f); lineTo(3f, 0f); lineTo(-3f, 6.5f) })
                Icon.UNDO -> c.drawPath(undo(), stroke)
                Icon.CUT -> {
                    c.drawCircle(-3.8f, 5.6f, 2.8f, stroke)
                    c.drawCircle(3.8f, 5.6f, 2.8f, stroke)
                    c.drawLine(-3f, 3.2f, 4.2f, -8f, stroke)
                    c.drawLine(3f, 3.2f, -4.2f, -8f, stroke)
                }
                Icon.COPY -> {
                    c.drawRoundRect(-7.5f, -8.5f, 2f, 3f, 2.2f, 2.2f, stroke)
                    fill.color = bg
                    c.drawRoundRect(-2.5f, -3.5f, 7.5f, 8.5f, 2.2f, 2.2f, fill)
                    c.drawRoundRect(-2.5f, -3.5f, 7.5f, 8.5f, 2.2f, 2.2f, stroke)
                }
                Icon.PASTE -> {
                    c.drawRoundRect(-6.5f, -7f, 6.5f, 9f, 2.5f, 2.5f, stroke)
                    c.drawRoundRect(-3.5f, -9.5f, 3.5f, -5f, 1.8f, 1.8f, stroke)
                    c.drawLine(0f, -1f, 0f, 5.5f, stroke)
                    c.drawLine(-3f, 2.7f, 0f, 5.7f, stroke)
                    c.drawLine(3f, 2.7f, 0f, 5.7f, stroke)
                }
                Icon.SELECT_ALL -> {
                    stroke.strokeCap = Paint.Cap.BUTT
                    stroke.pathEffect = DashPathEffect(floatArrayOf(2.6f, 2.4f), 0f)
                    c.drawRoundRect(-8f, -8f, 8f, 8f, 3f, 3f, stroke)
                    stroke.pathEffect = null
                    stroke.strokeCap = Paint.Cap.ROUND
                }
                Icon.CLOSE -> {
                    stroke.strokeWidth = 2.1f
                    c.drawLine(-5.5f, -5.5f, 5.5f, 5.5f, stroke)
                    c.drawLine(5.5f, -5.5f, -5.5f, 5.5f, stroke)
                    stroke.strokeWidth = 1.8f
                }
                Icon.BACKSPACE -> {
                    c.drawPath(
                        Path().apply {
                            moveTo(-9f, 0f); lineTo(-3.6f, -6.75f); lineTo(9f, -6.75f)
                            lineTo(9f, 6.75f); lineTo(-3.6f, 6.75f); close()
                        },
                        stroke,
                    )
                    c.drawLine(0.9f, -2.7f, 6.3f, 2.7f, stroke)
                    c.drawLine(6.3f, -2.7f, 0.9f, 2.7f, stroke)
                }
                Icon.PIN_ON, Icon.PIN_OFF -> {
                    val on = icon == Icon.PIN_ON
                    val color = if (on) p.accent else p.hint
                    val body = Path().apply {
                        moveTo(-2.5f, -8f); lineTo(2.5f, -8f); lineTo(2.5f, -2.5f)
                        lineTo(5f, 0.5f); lineTo(-5f, 0.5f); lineTo(-2.5f, -2.5f); close()
                    }
                    c.save()
                    c.rotate(35f)
                    if (on) {
                        fill.color = color
                        c.drawPath(body, fill)
                    }
                    stroke.color = color
                    c.drawPath(body, stroke)
                    c.drawLine(0f, 0.5f, 0f, 8f, stroke)
                    c.restore()
                }
            }
            c.restore()
        }

        private fun chevron(c: Canvas, path: Path) {
            stroke.strokeWidth = 2.1f
            c.drawPath(path, stroke)
            stroke.strokeWidth = 1.8f
        }

        private fun undo() = Path().apply {
            moveTo(7.65f, 6.3f); cubicTo(7.65f, -1.8f, 3.6f, -4.95f, -4.05f, -4.95f)
            moveTo(-1.35f, -9.45f); lineTo(-7.2f, -4.95f); lineTo(-1.35f, -0.45f)
        }
    }
}
