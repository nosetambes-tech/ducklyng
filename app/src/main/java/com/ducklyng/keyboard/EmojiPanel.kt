package com.ducklyng.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Panel de emojis con pestañas por categoría, botón ABC para volver y borrar. */
@SuppressLint("ClickableViewAccessibility")
class EmojiPanel(context: Context, private val callbacks: Callbacks) : LinearLayout(context) {

    interface Callbacks {
        fun onEmoji(emoji: String)
        fun onBack()
        fun onDelete()
    }

    private val palette = Palette.of(context)
    private val uiHandler = Handler(Looper.getMainLooper())
    private val grid = GridLayout(context)
    private val scroll = ScrollView(context)
    private val tabs = ArrayList<TextView>()
    private var current = 0

    init {
        orientation = VERTICAL
        setBackgroundColor(palette.bg)

        // pestañas
        val tabRow = LinearLayout(context).apply { orientation = HORIZONTAL }
        EmojiData.categories.forEachIndexed { i, (icon, _) ->
            val t = TextView(context).apply {
                text = icon
                gravity = Gravity.CENTER
                textSize = 20f
                setOnClickListener { select(i) }
            }
            tabs.add(t)
            tabRow.addView(t, LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
        }
        addView(tabRow, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44f)))

        // cuadrícula
        grid.columnCount = COLUMNS
        scroll.addView(grid, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // barra inferior
        val bottom = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8f), dp(4f), dp(8f), dp(4f))
        }
        bottom.addView(pillButton("ABC").apply { setOnClickListener { callbacks.onBack() } }, LayoutParams(dp(72f), dp(40f)))
        bottom.addView(View(context), LayoutParams(0, 1, 1f))
        val del = pillButton("⌫")
        del.setOnTouchListener(RepeatTouch { callbacks.onDelete() })
        bottom.addView(del, LayoutParams(dp(72f), dp(40f)))
        addView(bottom, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52f)))

        select(0)
    }

    private fun dp(v: Float) = Dims.dp(context, v).toInt()

    private fun pillButton(label: String): TextView = TextView(context).apply {
        text = label
        gravity = Gravity.CENTER
        textSize = 16f
        setTextColor(palette.text)
        background = GradientDrawable().apply {
            cornerRadius = Dims.dp(context, 20f)
            setColor(palette.fnKey)
        }
    }

    private fun select(index: Int) {
        current = index
        tabs.forEachIndexed { i, t ->
            t.background = if (i == index) {
                GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(palette.pressed)
                }
            } else {
                null
            }
        }
        grid.removeAllViews()
        val cellW = context.resources.displayMetrics.widthPixels / COLUMNS
        val cellH = dp(46f)
        for (e in EmojiData.categories[index].second) {
            val cell = TextView(context).apply {
                text = e
                gravity = Gravity.CENTER
                textSize = 26f
                setTextColor(Color.BLACK)
                setOnClickListener { callbacks.onEmoji(e) }
            }
            val lp = GridLayout.LayoutParams()
            lp.width = cellW
            lp.height = cellH
            grid.addView(cell, lp)
        }
        scroll.scrollTo(0, 0)
    }

    /** Ejecuta [action] al tocar y la repite mientras se mantenga pulsado. */
    private inner class RepeatTouch(private val action: () -> Unit) : OnTouchListener {
        private var runnable: Runnable? = null

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    action()
                    val r = object : Runnable {
                        override fun run() {
                            action()
                            uiHandler.postDelayed(this, 55)
                        }
                    }
                    runnable = r
                    uiHandler.postDelayed(r, 400)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    runnable?.let { uiHandler.removeCallbacks(it) }
                    runnable = null
                }
            }
            return true
        }
    }

    private companion object {
        const val COLUMNS = 8
    }
}
