package com.ducklyng.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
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
        fun onSuggestion(word: String)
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
    private val duck: Drawable? = context.getDrawable(R.drawable.ic_duck_logo)?.mutate()

    private val uiHandler = Handler(Looper.getMainLooper())
    private val longPressMs = ViewConfiguration.getLongPressTimeout().toLong()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

    // franja superior desplazable cuando los botones no caben
    /** Sugerencias del diccionario: si hay, se muestran en la franja en lugar de los botones. */
    var suggestions: List<String> = emptyList()
        set(value) {
            if (value == field) return
            field = value
            suggestKeys = value.map { Key(it, Codes.SUGGEST, style = Style.CHIP) }
            layoutSuggest()
            invalidate()
        }
    private var suggestKeys: List<Key> = emptyList()

    private var stripScroll = 0f
    private var stripMaxScroll = 0f
    private var chipAreaLeft = 0f

    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val iconStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val iconFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rect = RectF()
    private val regularFace: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    private val mediumFace: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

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

    private val undoPath = Path().apply {
        moveTo(0.85f, 0.7f); cubicTo(0.85f, -0.2f, 0.4f, -0.55f, -0.45f, -0.55f)
        moveTo(-0.15f, -1.05f); lineTo(-0.8f, -0.55f); lineTo(-0.15f, -0.05f)
    }

    private class PointerState(var key: Key?) {
        var longPress: Runnable? = null
        var repeat: Runnable? = null
        var alts: List<String>? = null
        var altIndex = 0
        var altLeft = 0f
        var consumed = false
        var fromStrip = false
        var scrolling = false
        var downX = 0f
        var startScroll = 0f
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
        val n = stripKeys.size
        chipAreaLeft = dp(12f + 36f + 6f)
        val areaW = width - chipAreaLeft - dp(6f)
        val chipW = (areaW / n).coerceIn(dp(34f), dp(46f))
        val chipH = dp(36f)
        val content = chipW * n
        stripMaxScroll = maxOf(0f, content - areaW)
        stripScroll = stripScroll.coerceIn(0f, stripMaxScroll)
        val startX = if (stripMaxScroll > 0f) chipAreaLeft else width - dp(6f) - content
        for ((i, k) in stripKeys.withIndex()) {
            k.w = chipW
            k.h = chipH
            k.x = startX + i * chipW
            k.y = (stripH - chipH) / 2
        }
        layoutSuggest()
    }

    private fun layoutSuggest() {
        val n = suggestKeys.size
        if (n == 0 || width <= 0) return
        val areaW = width - chipAreaLeft - dp(6f)
        val cellW = areaW / n
        for ((i, k) in suggestKeys.withIndex()) {
            k.x = chipAreaLeft + i * cellW
            k.w = cellW
            k.y = 0f
            k.h = stripH
        }
    }

    private fun keyAt(x: Float, y: Float): Key? {
        if (y < stripH) {
            if (x < chipAreaLeft) return null
            if (suggestKeys.isNotEmpty()) return suggestKeys.firstOrNull { x >= it.x && x < it.x + it.w }
            val xs = x + stripScroll
            return stripKeys.firstOrNull { xs >= it.x && xs < it.x + it.w }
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
            val sz = dp(36f).toInt()
            val l = dp(12f).toInt()
            val t = ((stripH - sz) / 2).toInt()
            it.setBounds(l, t, l + sz, t + sz)
            it.setTint(p.text)
            it.alpha = 235
            it.draw(canvas)
        }
        if (suggestKeys.isNotEmpty()) {
            drawSuggestions(canvas)
        } else {
            canvas.save()
            canvas.clipRect(chipAreaLeft, 0f, width.toFloat(), stripH)
            canvas.translate(-stripScroll, 0f)
            for (k in stripKeys) drawKey(canvas, k)
            canvas.restore()
        }
        for (row in rows) for (k in row) drawKey(canvas, k)

        for (i in 0 until pointers.size()) {
            val st = pointers.valueAt(i)
            val k = st.key ?: continue
            if (st.alts != null) drawPopup(canvas, k, st)
            else if (previewEnabled && k.code == 0) drawPreview(canvas, k)
        }
    }

    private fun drawSuggestions(c: Canvas) {
        val p = palette
        for ((i, k) in suggestKeys.withIndex()) {
            if (isPressed(k)) {
                rect.set(k.x + dp(3f), dp(5f), k.x + k.w - dp(3f), stripH - dp(5f))
                keyPaint.color = p.pressed
                c.drawRoundRect(rect, dp(12f), dp(12f), keyPaint)
            }
            if (i > 0) {
                keyPaint.color = p.hint
                keyPaint.alpha = 90
                c.drawRect(k.x - dp(0.5f), dp(14f), k.x + dp(0.5f), stripH - dp(14f), keyPaint)
                keyPaint.alpha = 255
            }
            textPaint.typeface = if (i == 0) mediumFace else regularFace
            textPaint.color = p.text
            textPaint.textAlign = Paint.Align.CENTER
            var size = sp(17f)
            textPaint.textSize = size
            val avail = k.w - dp(14f)
            while (textPaint.measureText(k.label) > avail && size > sp(11f)) {
                size -= sp(1f)
                textPaint.textSize = size
            }
            var label = k.label
            while (label.length > 2 && textPaint.measureText("$label…") > avail && textPaint.measureText(label) > avail) {
                label = label.dropLast(1)
            }
            if (label.length < k.label.length) label += "…"
            val fm = textPaint.fontMetrics
            c.drawText(label, k.x + k.w / 2, stripH / 2 - (fm.ascent + fm.descent) / 2, textPaint)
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
        val dy = if (pressed && k.style != Style.CHIP) dp(1.2f) else 0f
        val radius = dp(10f)

        if (k.style == Style.CHIP) {
            // botones de la franja: sin fondo, solo un círculo suave al pulsarlos
            if (pressed) {
                keyPaint.color = p.pressed
                c.drawCircle(k.x + k.w / 2, k.y + k.h / 2, minOf(k.w, k.h) / 2, keyPaint)
            }
            val ix = k.x + k.w / 2
            val iy = k.y + k.h / 2
            val chipBg = if (pressed) p.pressed else p.bg
            when (k.code) {
                Codes.EMOJI -> drawSmileIcon(c, ix, iy, p.text)
                Codes.CLIPBOARD -> drawClipboardIcon(c, ix, iy, p.text, false)
                Codes.PASTE -> drawClipboardIcon(c, ix, iy, p.text, true)
                Codes.UNDO -> drawIcon(c, undoPath, null, ix, iy, p.text)
                Codes.REDO -> drawIcon(c, undoPath, null, ix, iy, p.text, mirror = true)
                Codes.SELECT_ALL -> drawSelectAllIcon(c, ix, iy, p.text)
                Codes.COPY -> drawCopyIcon(c, ix, iy, p.text, chipBg)
                Codes.CURSOR_LEFT -> drawChevron(c, ix, iy, p.text, -1)
                Codes.CURSOR_RIGHT -> drawChevron(c, ix, iy, p.text, 1)
                else -> drawSlidersIcon(c, ix, iy, p.text, p.accent)
            }
            return
        }

        // sombra suave debajo de la tecla (desaparece al pulsar para dar sensación de hundirse)
        if (!pressed) {
            rect.set(k.x, k.y + dp(1.6f), k.x + k.w, k.y + k.h + dp(1.6f))
            keyPaint.color = p.shadow
            c.drawRoundRect(rect, radius, radius, keyPaint)
        }

        keyPaint.color = when {
            pressed -> p.pressed
            shiftActive -> if (shiftState == ShiftState.LOCKED) p.accent else p.pressed
            k.style == Style.ACCENT -> p.accent
            k.style == Style.FUNCTION -> p.fnKey
            else -> p.key
        }
        rect.set(k.x, k.y + dy, k.x + k.w, k.y + k.h + dy)
        c.drawRoundRect(rect, radius, radius, keyPaint)

        val cx = k.x + k.w / 2
        val cy = k.y + k.h / 2 + dy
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
            Codes.SPACE -> drawText(c, "D U C K L Y N G", cx, cy, sp(10f), p.hint)
            Codes.SYMBOLS, Codes.LETTERS, Codes.SYMBOLS2 -> drawText(c, k.label, cx, cy, sp(14f), fg, bold = true)
            else -> {
                drawText(c, displayLabel(k), cx, cy, sp(22f), fg)
                val hint = k.hint
                if (hint != null) {
                    textPaint.typeface = regularFace
                    textPaint.textAlign = Paint.Align.RIGHT
                    textPaint.textSize = sp(9f)
                    textPaint.color = p.hint
                    c.drawText(hint, k.x + k.w - dp(6f), k.y + dp(13f) + dy, textPaint)
                    textPaint.textAlign = Paint.Align.CENTER
                }
            }
        }
    }

    private fun drawText(
        c: Canvas, text: String, cx: Float, cy: Float, size: Float, color: Int, bold: Boolean = false,
    ) {
        textPaint.typeface = if (bold) mediumFace else regularFace
        textPaint.textSize = size
        textPaint.color = color
        textPaint.textAlign = Paint.Align.CENTER
        val fm = textPaint.fontMetrics
        c.drawText(text, cx, cy - (fm.ascent + fm.descent) / 2, textPaint)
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
        mirror: Boolean = false,
    ) {
        val s = dp(9f)
        c.save()
        c.translate(cx, cy)
        c.scale(if (mirror) -s else s, s)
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

    // Íconos de línea para la franja superior (en lugar de emojis de colores).

    private fun drawSmileIcon(c: Canvas, cx: Float, cy: Float, color: Int) {
        iconStroke.color = color
        iconStroke.strokeWidth = dp(1.7f)
        c.drawCircle(cx, cy, dp(9f), iconStroke)
        iconFill.color = color
        c.drawCircle(cx - dp(3.2f), cy - dp(2.6f), dp(1.2f), iconFill)
        c.drawCircle(cx + dp(3.2f), cy - dp(2.6f), dp(1.2f), iconFill)
        rect.set(cx - dp(4.8f), cy - dp(3.2f), cx + dp(4.8f), cy + dp(5.2f))
        c.drawArc(rect, 25f, 130f, false, iconStroke)
    }

    /** Portapapeles. Con [arrow] muestra una flecha hacia abajo (pegar); sin ella, renglones (historial). */
    private fun drawClipboardIcon(c: Canvas, cx: Float, cy: Float, color: Int, arrow: Boolean) {
        iconStroke.color = color
        iconStroke.strokeWidth = dp(1.7f)
        rect.set(cx - dp(6.5f), cy - dp(7f), cx + dp(6.5f), cy + dp(9f))
        c.drawRoundRect(rect, dp(2.5f), dp(2.5f), iconStroke)
        rect.set(cx - dp(3.5f), cy - dp(9.5f), cx + dp(3.5f), cy - dp(5f))
        c.drawRoundRect(rect, dp(1.8f), dp(1.8f), iconStroke)
        if (arrow) {
            c.drawLine(cx, cy - dp(1f), cx, cy + dp(5.5f), iconStroke)
            c.drawLine(cx - dp(3f), cy + dp(2.7f), cx, cy + dp(5.7f), iconStroke)
            c.drawLine(cx + dp(3f), cy + dp(2.7f), cx, cy + dp(5.7f), iconStroke)
        } else {
            c.drawLine(cx - dp(3.2f), cy - dp(0.5f), cx + dp(3.2f), cy - dp(0.5f), iconStroke)
            c.drawLine(cx - dp(3.2f), cy + dp(3.5f), cx + dp(3.2f), cy + dp(3.5f), iconStroke)
        }
    }

    private fun drawSelectAllIcon(c: Canvas, cx: Float, cy: Float, color: Int) {
        iconStroke.color = color
        iconStroke.strokeWidth = dp(1.7f)
        iconStroke.strokeCap = Paint.Cap.BUTT
        iconStroke.pathEffect = DashPathEffect(floatArrayOf(dp(2.6f), dp(2.4f)), 0f)
        rect.set(cx - dp(8f), cy - dp(8f), cx + dp(8f), cy + dp(8f))
        c.drawRoundRect(rect, dp(3f), dp(3f), iconStroke)
        iconStroke.pathEffect = null
        iconStroke.strokeCap = Paint.Cap.ROUND
    }

    private fun drawCopyIcon(c: Canvas, cx: Float, cy: Float, color: Int, bg: Int) {
        iconStroke.color = color
        iconStroke.strokeWidth = dp(1.7f)
        rect.set(cx - dp(7.5f), cy - dp(8.5f), cx + dp(2f), cy + dp(3f))
        c.drawRoundRect(rect, dp(2.2f), dp(2.2f), iconStroke)
        rect.set(cx - dp(2.5f), cy - dp(3.5f), cx + dp(7.5f), cy + dp(8.5f))
        keyPaint.color = bg
        c.drawRoundRect(rect, dp(2.2f), dp(2.2f), keyPaint)
        c.drawRoundRect(rect, dp(2.2f), dp(2.2f), iconStroke)
    }

    private fun drawChevron(c: Canvas, cx: Float, cy: Float, color: Int, dir: Int) {
        iconStroke.color = color
        iconStroke.strokeWidth = dp(2.1f)
        val a = -dp(3f) * dir
        c.drawLine(cx + a, cy - dp(6.5f), cx - a, cy, iconStroke)
        c.drawLine(cx - a, cy, cx + a, cy + dp(6.5f), iconStroke)
    }

    private fun drawSlidersIcon(c: Canvas, cx: Float, cy: Float, color: Int, knob: Int) {
        iconStroke.color = color
        iconStroke.strokeWidth = dp(1.7f)
        val ys = floatArrayOf(-6f, 0f, 6f)
        val ks = floatArrayOf(3f, -3f, 4f)
        for (i in ys.indices) {
            val y = cy + dp(ys[i])
            c.drawLine(cx - dp(8f), y, cx + dp(8f), y, iconStroke)
            iconFill.color = knob
            c.drawCircle(cx + dp(ks[i]), y, dp(2.7f), iconFill)
        }
    }

    private fun drawPreview(c: Canvas, k: Key) {
        val p = palette
        val w = maxOf(k.w * 1.3f, dp(52f))
        val h = dp(46f)
        val left = (k.x + k.w / 2 - w / 2).coerceIn(dp(2f), maxOf(dp(2f), width - w - dp(2f)))
        val top = maxOf(0f, k.y - h - dp(4f))
        rect.set(left, top + dp(1.6f), left + w, top + h + dp(1.6f))
        keyPaint.color = p.shadow
        c.drawRoundRect(rect, dp(12f), dp(12f), keyPaint)
        rect.set(left, top, left + w, top + h)
        keyPaint.color = p.popup
        c.drawRoundRect(rect, dp(12f), dp(12f), keyPaint)
        drawText(c, displayLabel(k), rect.centerX(), rect.centerY(), sp(28f), p.text)
    }

    private fun drawPopup(c: Canvas, k: Key, st: PointerState) {
        val alts = st.alts ?: return
        val p = palette
        val total = alts.size * altCellW
        val top = maxOf(0f, k.y - altCellH - dp(6f))
        rect.set(st.altLeft, top + dp(1.6f), st.altLeft + total, top + altCellH + dp(1.6f))
        keyPaint.color = p.shadow
        c.drawRoundRect(rect, dp(12f), dp(12f), keyPaint)
        rect.set(st.altLeft, top, st.altLeft + total, top + altCellH)
        keyPaint.color = p.popup
        c.drawRoundRect(rect, dp(12f), dp(12f), keyPaint)
        for ((i, a) in alts.withIndex()) {
            val l = st.altLeft + i * altCellW
            val selected = i == st.altIndex
            if (selected) {
                rect.set(l + dp(3f), top + dp(3f), l + altCellW - dp(3f), top + altCellH - dp(3f))
                keyPaint.color = p.accent
                c.drawRoundRect(rect, dp(9f), dp(9f), keyPaint)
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
                press(e.getPointerId(i), keyAt(e.getX(i), e.getY(i)), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until e.pointerCount) move(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> release(e.getPointerId(e.actionIndex))
            MotionEvent.ACTION_CANCEL -> cancelAll()
        }
        return true
    }

    private fun press(id: Int, key: Key?, x: Float, y: Float) {
        val st = PointerState(key)
        st.fromStrip = y < stripH
        st.downX = x
        st.startScroll = stripScroll
        pointers.put(id, st)
        if (key != null) {
            if (vibrateEnabled) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            beginKey(st, key)
        }
        invalidate()
    }

    private fun isCursor(code: Int) = code == Codes.CURSOR_LEFT || code == Codes.CURSOR_RIGHT

    private fun beginKey(st: PointerState, key: Key) {
        when {
            key.code == Codes.DELETE -> startDelete(st)
            isCursor(key.code) -> startCursorRepeat(st, key.code)
            else -> scheduleLongPress(st, key)
        }
    }

    /** Flechas del cursor: un toque mueve una posición; mantenidas, se repiten. */
    private fun startCursorRepeat(st: PointerState, code: Int) {
        val r = object : Runnable {
            override fun run() {
                st.consumed = true
                listener?.onCode(code)
                uiHandler.postDelayed(this, 55)
            }
        }
        st.repeat = r
        uiHandler.postDelayed(r, 350)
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
            key.code == Codes.PASTE -> {
                val r = Runnable {
                    st.consumed = true
                    listener?.onCode(Codes.CLIPBOARD)
                    invalidate()
                }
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
        if (st.fromStrip) {
            if (st.scrolling) {
                stripScroll = (st.startScroll + st.downX - x).coerceIn(0f, stripMaxScroll)
                invalidate()
                return
            }
            if (stripMaxScroll > 0f && suggestKeys.isEmpty() && Math.abs(x - st.downX) > touchSlop) {
                st.scrolling = true
                stopTimers(st)
                st.key = null
                st.consumed = true
                stripScroll = (st.startScroll + st.downX - x).coerceIn(0f, stripMaxScroll)
                invalidate()
                return
            }
        }
        val nk = if (st.fromStrip && y >= stripH) null else keyAt(x, y)
        if (nk !== st.key) {
            stopTimers(st)
            st.key = nk
            st.consumed = nk?.code == Codes.DELETE
            if (nk != null) beginKey(st, nk)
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
                when (k.code) {
                    0 -> listener?.onText(cased(k.label))
                    Codes.SUGGEST -> listener?.onSuggestion(k.label)
                    else -> listener?.onCode(k.code)
                }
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
