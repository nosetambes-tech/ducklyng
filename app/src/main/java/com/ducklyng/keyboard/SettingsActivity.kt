package com.ducklyng.keyboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Pantalla principal de la app: guía para activar el teclado y ajustes. */
class SettingsActivity : Activity() {

    private lateinit var enableStatus: TextView
    private lateinit var selectStatus: TextView
    private val dark by lazy { Palette.isDark(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(32))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(col, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        setContentView(scroll)

        // cabecera
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val badge = ImageView(this).apply {
            setImageResource(R.drawable.ic_robot_duck)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF14161D.toInt())
            }
        }
        header.addView(badge, LinearLayout.LayoutParams(dp(72), dp(72)))
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titles.addView(TextView(this).apply {
            text = "Ducklyng Teclado"
            textSize = 24f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        titles.addView(TextView(this).apply {
            text = "Teclado en español, rápido y sin internet"
            textSize = 14f
            alpha = 0.7f
        })
        header.addView(titles, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(16)
        })
        col.addView(header)

        // paso 1
        val step1 = card(col)
        step1.addView(title("1. Activar el teclado"))
        step1.addView(body("En la lista que se abre, enciende «Ducklyng»."))
        step1.addView(button("Abrir ajustes de teclados") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        })
        enableStatus = status()
        step1.addView(enableStatus)

        // paso 2
        val step2 = card(col)
        step2.addView(title("2. Usarlo como teclado actual"))
        step2.addView(body("Elige «Ducklyng» en el selector. Después, toca cualquier campo de texto para escribir."))
        step2.addView(button("Elegir teclado") {
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        })
        selectStatus = status()
        step2.addView(selectStatus)

        // prueba
        val test = card(col)
        test.addView(title("Pruébalo aquí"))
        test.addView(EditText(this).apply {
            hint = "Escribe un mensaje…"
            minLines = 3
            gravity = Gravity.TOP
            imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        })

        // ajustes
        val opts = card(col)
        opts.addView(title("Ajustes"))
        opts.addView(toggle("Vibración al teclear", Prefs.VIBRATE))
        opts.addView(toggle("Mayúscula automática", Prefs.AUTO_CAP))
        opts.addView(toggle("Vista previa de la tecla", Prefs.PREVIEW))
        opts.addView(toggle("Doble espacio escribe punto", Prefs.DOUBLE_SPACE))
        opts.addView(body("Altura del teclado").apply { setPadding(0, dp(12), 0, dp(4)) })
        val group = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val labels = listOf("Baja", "Normal", "Alta")
        val ids = labels.map { View.generateViewId() }
        labels.forEachIndexed { i, l ->
            group.addView(RadioButton(this).apply {
                id = ids[i]
                text = l
            }, RadioGroup.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        group.check(ids[Prefs.heightLevel(this)])
        group.setOnCheckedChangeListener { _, checkedId ->
            val idx = ids.indexOf(checkedId)
            if (idx >= 0) Prefs.setHeightLevel(this, idx)
        }
        opts.addView(group)

        // privacidad
        val priv = card(col)
        priv.addView(title("Privacidad"))
        priv.addView(body(
            "Esta app no tiene permiso de internet. Lo que escribes nunca sale de tu teléfono " +
                "y el teclado no guarda historial de lo que tecleas."
        ))
    }

    override fun onResume() {
        super.onResume()
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        val selected = current != null && current.startsWith("$packageName/")
        setStatus(enableStatus, enabled, "Activado", "Todavía no está activado")
        setStatus(selectStatus, selected, "Es tu teclado actual", "Todavía no es tu teclado actual")
    }

    // ------------------------------------------------------------------ ayudas de interfaz

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun card(parent: LinearLayout): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(if (dark) 0xFF1E2029.toInt() else 0xFFF3ECDD.toInt())
            }
        }
        parent.addView(c, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(16)
        })
        return c
    }

    private fun title(t: String) = TextView(this).apply {
        text = t
        textSize = 17f
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(0, 0, 0, dp(4))
    }

    private fun body(t: String) = TextView(this).apply {
        text = t
        textSize = 14f
        alpha = 0.85f
    }

    private fun status() = TextView(this).apply {
        textSize = 14f
        setPadding(0, dp(10), 0, 0)
    }

    private fun setStatus(v: TextView, ok: Boolean, yes: String, no: String) {
        v.text = if (ok) "✓ $yes" else "• $no"
        v.setTextColor(
            if (ok) (if (dark) 0xFF8FD694.toInt() else 0xFF2E7D32.toInt()) else (if (dark) 0xFFFFC83D.toInt() else 0xFF8A5A00.toInt())
        )
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(10)
        }
    }

    private fun toggle(label: String, key: String) = Switch(this).apply {
        text = label
        textSize = 15f
        isChecked = Prefs.get(this@SettingsActivity, key)
        setPadding(0, dp(8), 0, dp(8))
        setOnCheckedChangeListener { _, checked -> Prefs.set(this@SettingsActivity, key, checked) }
    }
}
