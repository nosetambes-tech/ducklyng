package com.ducklyng.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.util.SparseArray
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration

/**
 * Teclado dibujado a mano con Canvas: letras, símbolos, vista previa de tecla,
 * acentos con pulsación larga, borrado repetido y varios dedos a la vez.
 */
@SuppressLint("ClickableViewAccessibility")
class KeyboardView(context: Context) : View(context) {

    interface Listener {
        fun onText(text: String)
        fun onCode(code: Int)
    }

    var listener: Listener? = null

    var shiftState: ShiftState = ShiftState.OFF
        set(value) {
            field = value
            invalidate()
        }

    /** Texto de la tecla Enter cuando el campo pide una acción (Buscar, Enviar...). null = flecha. */
    var enterLabel: String? = null
        set(value) {
            field = value
            invalidate()
        }

    var previewEnabled = true
    var vibrateEnabled = true

    private var page = Page.LETTERS
    private val pageCache = HashMap<Page, List<List<Key>>>()
    private var rows: List<List<Key>> = rowsFor(Page.LETTERS)
    private val stripKeys = Layouts.stripKeys()
    private var palette = Palette.of(context)
    private val duck: Drawable? = context.getDrawable(R.drawable.ic_robot_duck)

    private val uiHandler = Handler(Looper.getMainLooper())
    private val longPressMs = ViewConfiguration.getLongPressTimeout().toLong()

    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val iconStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val iconFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rect = RectF()

    private val shiftPath = Path().apply {
        moveTo(0f, -1f); lineTo(1f, 0f); lineTo(0.5f, 0f); lineTo(0.5f, 0.9f)
        lineTo(-0.5f, 0.9f); lineTo(-0.5f, 0f); lineTo(-1f, 0f); close()
    }
    private val backspacePath = Path().apply {
        moveTo(-1f, 0f); lineTo(-0.4f, -0.75f); lineTo(1f, -0.75f)
        lineTo(1f, 0.75f); lineTo(-0.4f, 0.75f); close()
    }
    private val crossPath = Path().apply {
        moveTo(0.1f, -0.3f); lineTo(0.7f, 0.3f); moveTo(0.7f, -0.3f); lineTo(0.1f, 0.3f)
    }
    private val enterPath = Path().apply {
        moveTo(0.9f, -0.7f); lineTo(0.9f, 0.2f); lineTo(-0.9f, 0.2f)
        moveTo(-0.3f, -0.4f); lineTo(-0.9f, 0.2f); lineTo(-0.3f, 0.8f)
    }

    private class PointerState(var key: Key?) {
        var longPress: Runnable? = null
        var repeat: Runnable? = null
        var alts: List<String>? = null
        var altIndex = 0
        var altLeft = 0f
        var consumed = false
    }

    private val pointers = SparseArray<PointerState>()

    private fun dp(v: Float) = Dims.dp(context, v)
    private fun sp(v: Float) = Dims.sp(context, v)

    private val stripH get() = dp(Dims.STRIP_DP)
    private var rowH = Dims.rowPx(context)
    private val gap get() = dp(5f)
    private val altCellW get() = dp(42f)
    private val altCellH get() = dp(48f)

    private fun rowsFor(p: Page): List<List<Key>> = pageCache.getOrPut(p) { Layouts.build(p) }

    fun setPage(p: Page) {
        page = p
        rows = rowsFor(p)
        cancelAll()
        layoutKeys(width)
        invalidate()
    }

    fun refreshTheme() {
        palette = Palette.of(context)
        rowH = Dims.rowPx(context)
        layoutKeys(width)
        invalidate()
    }

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        refreshTheme()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), Dims.totalPx(context))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutKeys(w)
    }

    override fun onDetachedFromWindow() {
        cancelAll()
        super.onDetachedFromWindow()
    }

    // ------------------------------------------------------------------ posiciones

    private fun layoutKeys(width: Int) {
        if (width <= 0) return
        rowH = Dims.rowPx(context)
        val padX = dp(3f)
        val availW = width - 2 * padX
        val g = gap
        for ((r, row) in rows.withIndex()) {
            var total = 0f
            for (k in row) total += k.weight
            var x = padX
            val top = stripH + r * rowH + dp(2f)
            for (k in row) {
                val kw = availW * k.weight / total
                k.x = x + g / 2
                k.w = kw - g
                k.y = top + g / 2
                k.h = rowH - g
                x += kw
            }
        }
        val chipW = dp(44f)
        val chipH = dp(36f)
        var cx = width - dp(8f)
        for (k in stripKeys.asReversed()) {
            k.w = chipW
            k.h = chipH
            k.x = cx - chipW
            k.y = (stripH - chipH) / 2
            cx -= chipW + dp(6f)
        }
    }

    private fun keyAt(x: Float, y: Float): Key? {
        if (y < stripH) {
            val m = dp(5f)
            return stripKeys.firstOrNull {
                x >= it.x - m && x <= it.x + it.w + m && y >= it.y - m && y <= it.y + it.h + m
            }
        }
        if (rows.isEmpty()) return null
        val r = ((y - stripH) / rowH).toInt().coerceIn(0, rows.size - 1)
        val row = rows[r]
        val half = gap / 2
        return row.firstOrNull { x >= it.x - half && x < it.x + it.w + half }
            ?: if (x < 0) row.first() else row.last()
    }

    // ------------------------------------------------------------------ dibujo

    override fun onDraw(canvas: Canvas) {
        val p = palette
        canvas.drawColor(p.bg)

        duck?.let {
            val s = dp(30f).toInt()
            val l = dp(10f).toInt()
            val t = ((stripH - s) / 2).toInt()
            it.setBounds(l, t, l + s, t + s)
            it.draw(canvas)
        }
        for (k in stripKeys) drawKey(canvas, k)
        for (row in rows) for (k in row) drawKey(canvas, k)

        for (i in 0 until pointers.size()) {
            val st = pointers.valueAt(i)
            val k = st.key ?: continue
            if (st.alts != null) drawPopup(canvas, k, st)
            else if (previewEnabled && k.code == 0) drawPreview(canvas, k)
        }
    }

    private fun isPressed(k: Key): Boolean {
        for (i in 0 until pointers.size()) if (pointers.valueAt(i).key === k) return true
        return false
    }

    private fun displayLabel(k: Key): String =
        if (k.code == 0 && shiftState != ShiftState.OFF) k.label.uppercase() else k.label

    private fun drawKey(c: Canvas, k: Key) {
        val p = palette
        val pressed = isPressed(k)
        val shiftActive = k.code == Codes.SHIFT && shiftState != ShiftState.OFF
        keyPaint.color = when {
            pressed -> p.pressed
            shiftActive -> if (shiftState == ShiftState.LOCKED) p.accent else p.pressed
            k.style == Style.ACCENT -> p.accent
            k.style == Style.FUNCTION -> p.fnKey
            k.style == Style.CHIP -> p.chip
            else -> p.key
        }
        rect.set(k.x, k.y, k.x + k.w, k.y + k.h)
        val radius = dp(8f)
        c.drawRoundRect(rect, radius, radius, keyPaint)

        val cx = k.x + k.w / 2
        val cy = k.y + k.h / 2
        val onAccent = (k.style == Style.ACCENT && !pressed) ||
            (shiftActive && shiftState == ShiftState.LOCKED)
        val fg = if (onAccent) p.onAccent else p.text

        when (k.code) {
            Codes.SHIFT -> drawShiftIcon(c, cx, cy, fg, shiftActive)
            Codes.DELETE -> drawIcon(c, backspacePath, crossPath, cx, cy, fg)
            Codes.ENTER -> {
                val label = enterLabel
                if (label == null) {
                    drawIcon(c, enterPath, null, cx, cy, fg, fillMain = false)
                } else {
                    drawText(c, label, cx, cy, sp(15f), fg, bold = true)
                }
            }
            Codes.SPACE -> drawText(c, "Ducklyng", cx, cy, sp(12f), p.hint)
            Codes.EMOJI, Codes.PASTE, Codes.SETTINGS -> drawText(c, k.label, cx, cy, sp(20f), fg)
            Codes.SYMBOLS, Codes.LETTERS, Codes.SYMBOLS2 -> drawText(c, k.label, cx, cy, sp(15f), fg, bold = true)
            else -> {
                drawText(c, displayLabel(k), cx, cy, sp(22f), fg)
                val hint = k.hint
                if (hint != null) {
                    textPaint.textAlign = Paint.Align.RIGHT
                    textPaint.textSize = sp(10f)
                    textPaint.color = p.hint
                    textPaint.isFakeBoldText = false
                    c.drawText(hint, k.x + k.w - dp(5f), k.y + dp(13f), textPaint)
                    textPaint.textAlign = Paint.Align.CENTER
                }
            }
        }
    }

    private fun drawText(
        c: Canvas, text: String, cx: Float, cy: Float, size: Float, color: Int, bold: Boolean = false,
    ) {
        textPaint.textSize = size
        textPaint.color = color
        textPaint.isFakeBoldText = bold
        textPaint.textAlign = Paint.Align.CENTER
        val fm = textPaint.fontMetrics
        c.drawText(text, cx, cy - (fm.ascent + fm.descent) / 2, textPaint)
        textPaint.isFakeBoldText = false
    }

    private fun drawShiftIcon(c: Canvas, cx: Float, cy: Float, color: Int, filled: Boolean) {
        val s = dp(9f)
        c.save()
        c.translate(cx, cy - dp(1f))
        c.scale(s, s)
        if (filled) {
            iconFill.color = color
            c.drawPath(shiftPath, iconFill)
        } else {
            iconStroke.color = color
            iconStroke.strokeWidth = dp(1.8f) / s
            c.drawPath(shiftPath, iconStroke)
        }
        if (shiftState == ShiftState.LOCKED) {
            iconStroke.color = color
            iconStroke.strokeWidth = dp(1.8f) / s
            c.drawLine(-0.5f, 1.35f, 0.5f, 1.35f, iconStroke)
        }
        c.restore()
    }

    private fun drawIcon(
        c: Canvas, main: Path, extra: Path?, cx: Float, cy: Float, color: Int, fillMain: Boolean = false,
    ) {
        val s = dp(9f)
        c.save()
        c.translate(cx, cy)
        c.scale(s, s)
        iconStroke.color = color
        iconStroke.strokeWidth = dp(1.8f) / s
        if (fillMain) {
            iconFill.color = color
            c.drawPath(main, iconFill)
        } else {
            c.drawPath(main, iconStroke)
        }
        if (extra != null) c.drawPath(extra, iconStroke)
        c.restore()
    }

    private fun drawPreview(c: Canvas, k: Key) {
        val p = palette
        val w = maxOf(k.w * 1.3f, dp(52f))
        val h = dp(46f)
        val left = (k.x + k.w / 2 - w / 2).coerceIn(dp(2f), maxOf(dp(2f), width - w - dp(2f)))
        val top = maxOf(0f, k.y - h - dp(4f))
        rect.set(left, top, left + w, top + h)
        keyPaint.color = p.popup
        c.drawRoundRect(rect, dp(10f), dp(10f), keyPaint)
        drawText(c, displayLabel(k), rect.centerX(), rect.centerY(), sp(28f), p.text)
    }

    private fun drawPopup(c: Canvas, k: Key, st: PointerState) {
        val alts = st.alts ?: return
        val p = palette
        val total = alts.size * altCellW
        val top = maxOf(0f, k.y - altCellH - dp(6f))
        rect.set(st.altLeft, top, st.altLeft + total, top + altCellH)
        keyPaint.color = p.popup
        c.drawRoundRect(rect, dp(10f), dp(10f), keyPaint)
        for ((i, a) in alts.withIndex()) {
            val l = st.altLeft + i * altCellW
            val selected = i == st.altIndex
            if (selected) {
                rect.set(l + dp(2f), top + dp(2f), l + altCellW - dp(2f), top + altCellH - dp(2f))
                keyPaint.color = p.accent
                c.drawRoundRect(rect, dp(8f), dp(8f), keyPaint)
            }
            val label = if (shiftState != ShiftState.OFF) a.uppercase() else a
            drawText(c, label, l + altCellW / 2, top + altCellH / 2, sp(22f), if (selected) p.onAccent else p.text)
        }
    }

    // ------------------------------------------------------------------ toques

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                press(e.getPointerId(i), keyAt(e.getX(i), e.getY(i)))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) move(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> release(e.getPointerId(e.actionIndex))
            MotionEvent.ACTION_CANCEL -> cancelAll()
        }
        return true
    }

    private fun press(id: Int, key: Key?) {
        val st = PointerState(key)
        pointers.put(id, st)
        if (key != null) {
            if (vibrateEnabled) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            when (key.code) {
                Codes.DELETE -> startDelete(st)
                else -> scheduleLongPress(st, key)
            }
        }
        invalidate()
    }

    private fun startDelete(st: PointerState) {
        listener?.onCode(Codes.DELETE)
        st.consumed = true
        val r = object : Runnable {
            override fun run() {
                listener?.onCode(Codes.DELETE)
                uiHandler.postDelayed(this, 55)
            }
        }
        st.repeat = r
        uiHandler.postDelayed(r, 400)
    }

    private fun scheduleLongPress(st: PointerState, key: Key) {
        when {
            key.alts.isNotEmpty() -> {
                val r = Runnable { openPopup(st, key) }
                st.longPress = r
                uiHandler.postDelayed(r, longPressMs)
            }
            key.code == Codes.SPACE -> {
                val r = Runnable {
                    st.consumed = true
                    listener?.onCode(Codes.PICKER)
                    invalidate()
                }
                st.longPress = r
                uiHandler.postDelayed(r, longPressMs)
            }
        }
    }

    private fun openPopup(st: PointerState, key: Key) {
        st.alts = key.alts
        st.altIndex = 0
        val total = key.alts.size * altCellW
        st.altLeft = (key.x + key.w / 2 - total / 2).coerceIn(dp(2f), maxOf(dp(2f), width - total - dp(2f)))
        if (vibrateEnabled) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        invalidate()
    }

    private fun move(id: Int, x: Float, y: Float) {
        val st = pointers.get(id) ?: return
        val alts = st.alts
        if (alts != null) {
            st.altIndex = ((x - st.altLeft) / altCellW).toInt().coerceIn(0, alts.size - 1)
            invalidate()
            return
        }
        val nk = keyAt(x, y)
        if (nk !== st.key) {
            stopTimers(st)
            st.key = nk
            st.consumed = nk?.code == Codes.DELETE
            if (nk != null && nk.code != Codes.DELETE) scheduleLongPress(st, nk)
            invalidate()
        }
    }

    private fun release(id: Int) {
        val st = pointers.get(id) ?: return
        stopTimers(st)
        pointers.remove(id)
        val alts = st.alts
        if (alts != null) {
            listener?.onText(cased(alts[st.altIndex]))
        } else if (!st.consumed) {
            val k = st.key
            if (k != null) {
                if (k.code == 0) listener?.onText(cased(k.label)) else listener?.onCode(k.code)
            }
        }
        invalidate()
    }

    private fun cased(t: String) = if (shiftState != ShiftState.OFF) t.uppercase() else t

    private fun stopTimers(st: PointerState) {
        st.longPress?.let { uiHandler.removeCallbacks(it) }
        st.repeat?.let { uiHandler.removeCallbacks(it) }
        st.longPress = null
        st.repeat = null
    }

    private fun cancelAll() {
        for (i in 0 until pointers.size()) stopTimers(pointers.valueAt(i))
        pointers.clear()
        invalidate()
    }
}
