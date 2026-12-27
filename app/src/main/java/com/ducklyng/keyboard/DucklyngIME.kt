package com.ducklyng.keyboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class DucklyngIME : InputMethodService(), KeyboardView.Listener {

    private var keyboard: KeyboardView? = null
    private var emoji: EmojiPanel? = null
    private var clipPanel: ClipboardPanel? = null
    private var clipboard: ClipboardManager? = null
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { captureClip() }

    private var shift = ShiftState.OFF
    private var page = Page.LETTERS
    private var lastShiftTap = 0L
    private var lastSpace = 0L
    private var builtHeightLevel = -1
    private var builtTheme = -1
    private var suggestAllowed = false
    private var learnAllowed = false

    override fun onCreate() {
        super.onCreate()
        clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.addPrimaryClipChangedListener(clipListener)
        Dictionary.load(this)
    }

    override fun onDestroy() {
        clipboard?.removePrimaryClipChangedListener(clipListener)
        super.onDestroy()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        builtHeightLevel = Prefs.heightLevel(this)
        builtTheme = Palette.themeKey(this)
        val heightPx = Dims.totalPx(this)
        val root = FrameLayout(this)
        root.setBackgroundColor(Palette.of(this).bg)
        if (Build.VERSION.SDK_INT >= 35) {
            // Android 15+: la ventana del teclado se dibuja bajo la barra de navegación.
            ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
                val bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
                v.setPadding(0, 0, 0, bars.bottom)
                insets
            }
        }

        val kv = KeyboardView(this)
        kv.listener = this
        val ep = EmojiPanel(this, object : EmojiPanel.Callbacks {
            override fun onEmoji(emoji: String) {
                currentInputConnection?.commitText(emoji, 1)
            }

            override fun onBack() = showKeyboardPanel()

            override fun onDelete() = deleteOne()
        })

        val cp = ClipboardPanel(this, object : ClipboardPanel.Callbacks {
            override fun onPick(text: String) {
                currentInputConnection?.commitText(text, 1)
                showKeyboardPanel()
                applyAutoCap()
            }

            override fun onBack() = showKeyboardPanel()

            override fun onAction(code: Int) = onCode(code)
        })

        root.addView(kv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx))
        root.addView(ep, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx))
        root.addView(cp, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx))
        ep.visibility = View.GONE
        cp.visibility = View.GONE
        keyboard = kv
        emoji = ep
        clipPanel = cp
        return root
    }

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (builtHeightLevel != Prefs.heightLevel(this) || builtTheme != Palette.themeKey(this)) {
            setInputView(onCreateInputView())
        }
        captureClip()
        val kv = keyboard ?: return
        kv.refreshTheme()
        kv.previewEnabled = Prefs.get(this, Prefs.PREVIEW)
        kv.vibrateEnabled = Prefs.get(this, Prefs.VIBRATE)
        showKeyboardPanel()

        // diccionario: no en contraseñas, correos ni direcciones web
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        val cls0 = info.inputType and InputType.TYPE_MASK_CLASS
        val sensitiveField = (cls0 == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_URI
            )) || (cls0 == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        val isText = cls0 == InputType.TYPE_CLASS_TEXT
        suggestAllowed = isText && !sensitiveField && Prefs.get(this, Prefs.SUGGEST)
        learnAllowed = suggestAllowed && Prefs.get(this, Prefs.LEARN) &&
            (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) == 0
        kv.suggestions = emptyList()

        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        page = if (cls == InputType.TYPE_CLASS_NUMBER ||
            cls == InputType.TYPE_CLASS_PHONE ||
            cls == InputType.TYPE_CLASS_DATETIME
        ) Page.SYMBOLS else Page.LETTERS
        kv.setPage(page)
        kv.enterLabel = enterLabelFor(info)
        setShift(ShiftState.OFF)
        applyAutoCap()
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        applyAutoCap()
        updateSuggestions()
    }

    // ------------------------------------------------------------------ diccionario

    /** Letras justo antes del cursor (la palabra que se está escribiendo). */
    private fun currentWord(): String {
        val ic = currentInputConnection ?: return ""
        val before = ic.getTextBeforeCursor(32, 0)?.toString() ?: return ""
        var i = before.length
        while (i > 0 && before[i - 1].isLetter()) i--
        if (before.length - i > 25) return ""
        return before.substring(i)
    }

    private fun updateSuggestions() {
        val kv = keyboard ?: return
        if (!suggestAllowed || page != Page.LETTERS) {
            kv.suggestions = emptyList()
            return
        }
        val ic = currentInputConnection
        // si el cursor está en medio de una palabra no se sugiere nada
        val after = ic?.getTextAfterCursor(1, 0)
        val w = if (after != null && after.isNotEmpty() && after[0].isLetter()) "" else currentWord()
        if (w.isEmpty()) {
            kv.suggestions = emptyList()
            return
        }
        kv.suggestions = Dictionary.suggest(this, w)
    }

    /** Antes de escribir un espacio o signo: apunta la palabra que acabas de terminar. */
    private fun learnCurrentWord() {
        if (!learnAllowed) return
        val w = currentWord()
        if (w.isNotEmpty()) Dictionary.learn(this, w)
    }

    override fun onSuggestion(word: String) {
        val ic = currentInputConnection ?: return
        val typed = currentWord()
        val cased = when {
            typed.length > 1 && typed.all { it.isUpperCase() } -> word.uppercase()
            typed.isNotEmpty() && typed[0].isUpperCase() -> word.replaceFirstChar { it.uppercase() }
            else -> word
        }
        ic.beginBatchEdit()
        if (typed.isNotEmpty()) ic.deleteSurroundingText(typed.length, 0)
        ic.commitText("$cased ", 1)
        ic.endBatchEdit()
        lastSpace = 0L
        if (shift == ShiftState.ON) setShift(ShiftState.OFF)
        applyAutoCap()
        updateSuggestions()
    }

    // ------------------------------------------------------------------ teclas

    override fun onText(text: String) {
        if (text.length == 1 && !text[0].isLetter()) learnCurrentWord()
        currentInputConnection?.commitText(text, 1)
        lastSpace = 0L
        if (shift == ShiftState.ON) setShift(ShiftState.OFF)
        applyAutoCap()
        updateSuggestions()
    }

    override fun onCode(code: Int) {
        when (code) {
            Codes.SHIFT -> toggleShift()
            Codes.SYMBOLS -> changePage(Page.SYMBOLS)
            Codes.SYMBOLS2 -> changePage(Page.SYMBOLS2)
            Codes.LETTERS -> changePage(Page.LETTERS)
            Codes.DELETE -> deleteOne()
            Codes.ENTER -> pressEnter()
            Codes.SPACE -> pressSpace()
            Codes.EMOJI -> showEmojiPanel()
            Codes.CLIPBOARD -> showClipPanel()
            Codes.PASTE -> paste()
            Codes.SETTINGS -> openSettings()
            Codes.PICKER -> showPicker()
            Codes.UNDO -> editAction(android.R.id.undo, KeyEvent.KEYCODE_Z, false)
            Codes.REDO -> editAction(android.R.id.redo, KeyEvent.KEYCODE_Z, true)
            Codes.SELECT_ALL -> editAction(android.R.id.selectAll, KeyEvent.KEYCODE_A, false)
            Codes.COPY -> copySelection()
            Codes.CURSOR_LEFT -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
            Codes.CURSOR_RIGHT -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT)
            Codes.CURSOR_UP -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP)
            Codes.CURSOR_DOWN -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN)
            Codes.CUT -> cutSelection()
        }
    }

    /** Deshacer / rehacer / seleccionar todo: primero la acción nativa del campo, si no, Ctrl+tecla. */
    private fun editAction(menuId: Int, keyCode: Int, shiftKey: Boolean) {
        val ic = currentInputConnection ?: return
        if (!ic.performContextMenuAction(menuId)) sendCtrl(ic, keyCode, shiftKey)
        lastSpace = 0L
    }

    private fun sendCtrl(ic: android.view.inputmethod.InputConnection, keyCode: Int, shiftKey: Boolean) {
        val now = SystemClock.uptimeMillis()
        var meta = KeyEvent.META_CTRL_ON
        if (shiftKey) meta = meta or KeyEvent.META_SHIFT_ON
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, meta))
    }

    private fun copySelection() {
        val sel = currentInputConnection?.getSelectedText(0)
        if (sel.isNullOrEmpty()) {
            Toast.makeText(this, "Selecciona texto para copiarlo", Toast.LENGTH_SHORT).show()
            return
        }
        clipboard?.setPrimaryClip(ClipData.newPlainText("Tecladito", sel))
        captureClip()
        clipPanel?.takeIf { it.visibility == View.VISIBLE }?.refresh()
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(this, "Copiado", Toast.LENGTH_SHORT).show()
    }

    private fun cutSelection() {
        val ic = currentInputConnection ?: return
        val sel = ic.getSelectedText(0)
        if (sel.isNullOrEmpty()) {
            Toast.makeText(this, "Selecciona texto para cortarlo", Toast.LENGTH_SHORT).show()
            return
        }
        clipboard?.setPrimaryClip(ClipData.newPlainText("Tecladito", sel))
        captureClip()
        ic.commitText("", 1)
        clipPanel?.takeIf { it.visibility == View.VISIBLE }?.refresh()
        applyAutoCap()
    }

    private fun toggleShift() {
        val now = SystemClock.uptimeMillis()
        when {
            shift == ShiftState.LOCKED -> setShift(ShiftState.OFF)
            shift == ShiftState.ON && now - lastShiftTap < 350 -> setShift(ShiftState.LOCKED)
            shift == ShiftState.ON -> setShift(ShiftState.OFF)
            else -> setShift(ShiftState.ON)
        }
        lastShiftTap = now
    }

    private fun setShift(s: ShiftState) {
        shift = s
        keyboard?.shiftState = s
    }

    private fun changePage(p: Page) {
        page = p
        keyboard?.setPage(p)
        if (p == Page.LETTERS) applyAutoCap()
        updateSuggestions()
    }

    /** Mayúscula automática al empezar frase/campo, según lo que pida el campo de texto. */
    private fun applyAutoCap() {
        if (shift == ShiftState.LOCKED || page != Page.LETTERS) return
        if (!Prefs.get(this, Prefs.AUTO_CAP)) return
        val info = currentInputEditorInfo ?: return
        if (info.inputType == InputType.TYPE_NULL) return
        val ic = currentInputConnection ?: return
        val caps = ic.getCursorCapsMode(info.inputType)
        setShift(if (caps != 0) ShiftState.ON else ShiftState.OFF)
    }

    private fun deleteOne() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (selected != null && selected.isNotEmpty()) {
            ic.commitText("", 1)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        }
        lastSpace = 0L
        applyAutoCap()
        updateSuggestions()
    }

    private fun pressEnter() {
        val ic = currentInputConnection ?: return
        learnCurrentWord()
        val info = currentInputEditorInfo
        val options = info?.imeOptions ?: 0
        val action = options and EditorInfo.IME_MASK_ACTION
        val plain = info == null ||
            (options and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0 ||
            action == EditorInfo.IME_ACTION_NONE ||
            action == EditorInfo.IME_ACTION_UNSPECIFIED
        if (plain) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER) else ic.performEditorAction(action)
        lastSpace = 0L
        applyAutoCap()
    }

    private fun pressSpace() {
        val ic = currentInputConnection ?: return
        learnCurrentWord()
        val now = SystemClock.uptimeMillis()
        var handled = false
        if (Prefs.get(this, Prefs.DOUBLE_SPACE) && now - lastSpace < 350) {
            val before = ic.getTextBeforeCursor(2, 0)
            if (before != null && before.length == 2 && before[1] == ' ' && before[0] !in " .,;:!?¿¡") {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                handled = true
            }
        }
        if (!handled) ic.commitText(" ", 1)
        lastSpace = if (handled) 0L else now
        applyAutoCap()
        updateSuggestions()
    }

    private fun paste() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = cm?.primaryClip
        val text = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).coerceToText(this)?.toString() else null
        if (text.isNullOrEmpty()) {
            Toast.makeText(this, "El portapapeles está vacío", Toast.LENGTH_SHORT).show()
        } else {
            currentInputConnection?.commitText(text, 1)
            applyAutoCap()
        }
    }

    private fun openSettings() {
        val i = Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(i)
    }

    private fun showPicker() {
        (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.showInputMethodPicker()
    }

    private fun showEmojiPanel() {
        keyboard?.visibility = View.GONE
        clipPanel?.visibility = View.GONE
        emoji?.visibility = View.VISIBLE
    }

    private fun showClipPanel() {
        captureClip()
        clipPanel?.refresh()
        keyboard?.visibility = View.GONE
        emoji?.visibility = View.GONE
        clipPanel?.visibility = View.VISIBLE
    }

    private fun showKeyboardPanel() {
        emoji?.visibility = View.GONE
        clipPanel?.visibility = View.GONE
        keyboard?.visibility = View.VISIBLE
    }

    /** Guarda en el historial lo último que se copió (si el historial está activo y no es contenido sensible). */
    private fun captureClip() {
        if (!Prefs.get(this, Prefs.CLIP_HISTORY)) return
        val cm = clipboard ?: return
        val clip: ClipData? = try {
            cm.primaryClip
        } catch (e: SecurityException) {
            null
        }
        if (clip == null || clip.itemCount == 0) return
        val sensitive = clip.description?.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true
        if (sensitive) return
        val text = clip.getItemAt(0).coerceToText(this)?.toString() ?: return
        ClipHistory.add(this, text)
    }

    private fun enterLabelFor(info: EditorInfo): String? {
        if ((info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0) return null
        return when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_GO -> "Ir"
            EditorInfo.IME_ACTION_SEARCH -> "Buscar"
            EditorInfo.IME_ACTION_SEND -> "Enviar"
            EditorInfo.IME_ACTION_NEXT -> "Sig."
            EditorInfo.IME_ACTION_DONE -> "Listo"
            else -> null
        }
    }
}
