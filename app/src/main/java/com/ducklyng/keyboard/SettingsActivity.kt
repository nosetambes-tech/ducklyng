package com.ducklyng.keyboard

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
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
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/** Pantalla principal de la app: guía para activar el teclado y ajustes. */
class SettingsActivity : Activity() {

    private lateinit var enableStatus: TextView
    private lateinit var selectStatus: TextView
    private val dark by lazy { Palette.isDark(this) }
    private val pal by lazy { Palette.of(this) }

    private val cardColor get() = if (dark) 0xFF171920.toInt() else 0xFFFAF7F0.toInt()
    private val cardBorder get() = if (dark) 0xFF262935.toInt() else 0xFFE2DCCD.toInt()
    private val medium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(ColorDrawable(pal.bg))
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(36))
        }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(pal.bg)
            isFillViewport = true
            addView(col, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        setContentView(scroll)

        // cabecera con el pato
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val badge = ImageView(this).apply {
            setImageResource(R.drawable.ic_duck_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF0E0F13.toInt())
            }
        }
        header.addView(badge, LinearLayout.LayoutParams(dp(88), dp(88)))
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titles.addView(TextView(this).apply {
            text = "Ducklyng"
            textSize = 28f
            typeface = medium
            setTextColor(pal.text)
        })
        titles.addView(TextView(this).apply {
            text = "Teclado en español, rápido y sin internet"
            textSize = 14f
            setTextColor(pal.hint)
        })
        header.addView(titles, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(16)
        })
        col.addView(header)

        // paso 1
        val step1 = card(col)
        step1.addView(title("1  ·  Activar el teclado"))
        step1.addView(body("En la lista que se abre, enciende «Ducklyng»."))
        step1.addView(primaryButton("Abrir ajustes de teclados") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        })
        enableStatus = status()
        step1.addView(enableStatus)

        // paso 2
        val step2 = card(col)
        step2.addView(title("2  ·  Usarlo como teclado actual"))
        step2.addView(body("Elige «Ducklyng» en el selector. Después, toca cualquier campo de texto para escribir."))
        step2.addView(primaryButton("Elegir teclado") {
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
            textSize = 16f
            setTextColor(pal.text)
            setHintTextColor(pal.hint)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(pal.key)
                setStroke(dp(1), cardBorder)
            }
            imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
        })

        // ajustes
        val opts = card(col)
        opts.addView(title("Ajustes"))
        opts.addView(toggle("Vibración al teclear", Prefs.VIBRATE))
        opts.addView(toggle("Mayúscula automática", Prefs.AUTO_CAP))
        opts.addView(toggle("Vista previa de la tecla", Prefs.PREVIEW))
        opts.addView(toggle("Doble espacio escribe punto", Prefs.DOUBLE_SPACE))
        opts.addView(toggle("Diccionario: sugerencias de palabras", Prefs.SUGGEST))
        opts.addView(toggle("Aprender las palabras que escribo", Prefs.LEARN))
        opts.addView(secondaryButton("Borrar palabras aprendidas") {
            Dictionary.clearLearned(this)
            Toast.makeText(this, "Palabras aprendidas borradas", Toast.LENGTH_SHORT).show()
        })
        opts.addView(body("Altura del teclado").apply { setPadding(0, dp(14), 0, dp(2)) })
        val group = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val labels = listOf("Baja", "Normal", "Alta")
        val ids = labels.map { View.generateViewId() }
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        labels.forEachIndexed { i, l ->
            group.addView(RadioButton(this).apply {
                id = ids[i]
                text = l
                setTextColor(pal.text)
                buttonTintList = ColorStateList(states, intArrayOf(pal.accent, pal.hint))
            }, RadioGroup.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        group.check(ids[Prefs.heightLevel(this)])
        group.setOnCheckedChangeListener { _, checkedId ->
            val idx = ids.indexOf(checkedId)
            if (idx >= 0) Prefs.setHeightLevel(this, idx)
        }
        opts.addView(group)

        // apariencia
        val look = card(col)
        look.addView(title("Apariencia"))
        look.addView(body("Modo").apply { setPadding(0, dp(6), 0, dp(2)) })
        val modeGroup = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val modeLabels = listOf("Automático", "Oscuro", "Claro")
        val modeIds = modeLabels.map { View.generateViewId() }
        val modeStates = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        modeLabels.forEachIndexed { i, l ->
            modeGroup.addView(RadioButton(this).apply {
                id = modeIds[i]
                text = l
                setTextColor(pal.text)
                buttonTintList = ColorStateList(modeStates, intArrayOf(pal.accent, pal.hint))
            }, RadioGroup.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        modeGroup.check(modeIds[Prefs.themeMode(this)])
        modeGroup.setOnCheckedChangeListener { _, checkedId ->
            val idx = modeIds.indexOf(checkedId)
            if (idx >= 0 && idx != Prefs.themeMode(this)) {
                Prefs.setThemeMode(this, idx)
                recreate()
            }
        }
        look.addView(modeGroup)
        look.addView(body("Color").apply { setPadding(0, dp(14), 0, dp(8)) })
        val swatches = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val current = Prefs.accentIndex(this)
        Palette.ACCENTS.forEachIndexed { i, (name, color) ->
            val dot = View(this).apply {
                contentDescription = name
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    if (i == current) setStroke(dp(3), pal.text) else setStroke(dp(1), cardBorder)
                }
                setOnClickListener {
                    if (i != Prefs.accentIndex(this@SettingsActivity)) {
                        Prefs.setAccentIndex(this@SettingsActivity, i)
                        recreate()
                    }
                }
            }
            swatches.addView(dot, LinearLayout.LayoutParams(0, dp(32), 1f).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            })
        }
        look.addView(swatches)
        look.addView(body("El cambio se aplica al teclado la próxima vez que lo abras.").apply {
            setPadding(0, dp(10), 0, 0)
            textSize = 13f
        })

        // portapapeles
        val clip = card(col)
        clip.addView(title("Portapapeles"))
        clip.addView(body("Toca el botón de portapapeles de la barra superior (o mantén pulsado el de pegar) para ver lo que copiaste y volver a usarlo. Fija con el pin lo que quieras conservar; mantén pulsada una tarjeta para quitarla."))
        clip.addView(toggle("Guardar historial de lo copiado", Prefs.CLIP_HISTORY))
        clip.addView(secondaryButton("Borrar historial") {
            ClipHistory.clear(this)
            Toast.makeText(this, "Historial borrado", Toast.LENGTH_SHORT).show()
        })

        // privacidad
        val priv = card(col)
        priv.addView(title("Privacidad"))
        priv.addView(body(
            "Esta app no tiene permiso de internet: nada de lo que escribes sale de tu teléfono y el teclado " +
                "no guarda lo que tecleas. Solo se guardan en el teléfono el historial del portapapeles y, si " +
                "lo dejas activado, las palabras nuevas que no están en el diccionario (nunca en campos de " +
                "contraseña, correo o direcciones web). Puedes apagarlo o borrarlo cuando quieras."
        ))
        priv.addView(body(
            "Diccionario: lista de palabras en español basada en FrequencyWords de Hermit Dave " +
                "(licencia CC BY-SA 4.0)."
        ).apply {
            textSize = 12f
            setPadding(0, dp(10), 0, 0)
        })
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
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(cardColor)
                setStroke(dp(1), cardBorder)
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
        typeface = medium
        setTextColor(pal.text)
        setPadding(0, 0, 0, dp(4))
    }

    private fun body(t: String) = TextView(this).apply {
        text = t
        textSize = 14f
        setTextColor(pal.text)
        alpha = 0.72f
    }

    private fun status() = TextView(this).apply {
        textSize = 14f
        typeface = medium
        setPadding(0, dp(12), 0, 0)
    }

    private fun setStatus(v: TextView, ok: Boolean, yes: String, no: String) {
        v.text = if (ok) "✓  $yes" else "•  $no"
        v.setTextColor(
            if (ok) (if (dark) 0xFF8FD694.toInt() else 0xFF2E7D32.toInt()) else pal.accent
        )
    }

    private fun primaryButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 15f
        typeface = medium
        setTextColor(pal.onAccent)
        stateListAnimator = null
        background = RippleDrawable(
            ColorStateList.valueOf(0x33000000),
            GradientDrawable().apply {
                cornerRadius = dp(26).toFloat()
                setColor(pal.accent)
            },
            null,
        )
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)).apply {
            topMargin = dp(14)
        }
    }

    private fun secondaryButton(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 15f
        typeface = medium
        setTextColor(pal.text)
        stateListAnimator = null
        background = RippleDrawable(
            ColorStateList.valueOf(0x22888888),
            GradientDrawable().apply {
                cornerRadius = dp(26).toFloat()
                setColor(0x00000000)
                setStroke(dp(1), pal.hint)
            },
            null,
        )
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
            topMargin = dp(12)
        }
    }

    private fun toggle(label: String, key: String) = Switch(this).apply {
        text = label
        textSize = 15f
        setTextColor(pal.text)
        isChecked = Prefs.get(this@SettingsActivity, key)
        setPadding(0, dp(10), 0, dp(10))
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        thumbTintList = ColorStateList(states, intArrayOf(pal.accent, pal.hint))
        trackTintList = ColorStateList(states, intArrayOf((pal.accent and 0x00FFFFFF) or 0x66000000, pal.chip))
        setOnCheckedChangeListener { _, checked -> Prefs.set(this@SettingsActivity, key, checked) }
    }
}
