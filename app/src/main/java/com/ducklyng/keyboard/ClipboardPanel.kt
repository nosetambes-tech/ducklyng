package com.ducklyng.keyboard

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Panel con lo que copiaste: toca un elemento para insertarlo, ✕ para quitarlo. */
class ClipboardPanel(context: Context, private val callbacks: Callbacks) : LinearLayout(context) {

    interface Callbacks {
        fun onPick(text: String)
        fun onBack()
    }

    private val palette = Palette.of(context)
    private val list = LinearLayout(context).apply { orientation = VERTICAL }
    private val scroll = ScrollView(context)

    init {
        orientation = VERTICAL
        setBackgroundColor(palette.bg)

        val header = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18f), 0, dp(10f), 0)
        }
        header.addView(
            TextView(context).apply {
                text = "Portapapeles"
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(palette.text)
            },
            LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        header.addView(
            TextView(context).apply {
                text = "Borrar todo"
                textSize = 14f
                setTextColor(palette.accent)
                setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
                setOnClickListener {
                    ClipHistory.clear(context)
                    refresh()
                }
            },
            LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        addView(header, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44f)))

        scroll.addView(list, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        addView(scroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val bottom = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8f), dp(4f), dp(8f), dp(4f))
        }
        bottom.addView(
            TextView(context).apply {
                text = "ABC"
                gravity = Gravity.CENTER
                textSize = 15f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(palette.text)
                background = GradientDrawable().apply {
                    cornerRadius = Dims.dp(context, 20f)
                    setColor(palette.fnKey)
                }
                setOnClickListener { callbacks.onBack() }
            },
            LayoutParams(dp(72f), dp(40f)),
        )
        addView(bottom, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52f)))

        refresh()
    }

    private fun dp(v: Float) = Dims.dp(context, v).toInt()

    /** Vuelve a leer el historial; se llama cada vez que se muestra el panel. */
    fun refresh() {
        list.removeAllViews()
        scroll.scrollTo(0, 0)

        if (!Prefs.get(context, Prefs.CLIP_HISTORY)) {
            list.addView(message("El historial del portapapeles está apagado. Puedes encenderlo en los ajustes de Ducklyng."))
            return
        }
        val items = ClipHistory.all(context)
        if (items.isEmpty()) {
            list.addView(message("Aún no hay nada. Lo que copies mientras uses este teclado aparecerá aquí."))
            return
        }
        for (item in items) list.addView(row(item))
    }

    private fun message(t: String) = TextView(context).apply {
        text = t
        textSize = 14f
        gravity = Gravity.CENTER
        setTextColor(palette.hint)
        setPadding(dp(28f), dp(36f), dp(28f), dp(12f))
    }

    private fun row(item: String): LinearLayout {
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = Dims.dp(context, 12f)
                setColor(palette.key)
            }
        }
        row.addView(
            TextView(context).apply {
                text = item
                textSize = 14f
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(palette.text)
                setPadding(dp(14f), dp(10f), dp(6f), dp(10f))
                setOnClickListener { callbacks.onPick(item) }
            },
            LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        row.addView(
            TextView(context).apply {
                text = "✕"
                textSize = 15f
                gravity = Gravity.CENTER
                setTextColor(palette.hint)
                setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
                setOnClickListener {
                    ClipHistory.remove(context, item)
                    refresh()
                }
            },
            LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        val lp = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        lp.setMargins(dp(10f), dp(4f), dp(10f), dp(4f))
        row.layoutParams = lp
        return row
    }
}
