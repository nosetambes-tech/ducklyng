package com.ducklyng.keyboard

object Codes {
    const val SPACE = 32
    const val SHIFT = -1
    const val SYMBOLS = -2
    const val LETTERS = -3
    const val ENTER = -4
    const val DELETE = -5
    const val SYMBOLS2 = -6
    const val EMOJI = -7
    const val PASTE = -8
    const val SETTINGS = -9
    const val PICKER = -10
    const val CLIPBOARD = -11
    const val UNDO = -12
    const val REDO = -13
    const val SELECT_ALL = -14
    const val COPY = -15
    const val CURSOR_LEFT = -16
    const val CURSOR_RIGHT = -17
    const val CURSOR_UP = -18
    const val CURSOR_DOWN = -19
    const val CUT = -20
    const val SUGGEST = -30
}

enum class Style { NORMAL, FUNCTION, ACCENT, CHIP }

enum class Page { LETTERS, SYMBOLS, SYMBOLS2 }

enum class ShiftState { OFF, ON, LOCKED }

/** Una tecla. [code] = 0 significa que escribe su [label] como texto. */
class Key(
    val label: String,
    val code: Int = 0,
    val weight: Float = 1f,
    val style: Style = Style.NORMAL,
    val alts: List<String> = emptyList(),
    val hint: String? = null,
) {
    var x = 0f
    var y = 0f
    var w = 0f
    var h = 0f
}

object Layouts {

    private val ACCENTS = mapOf(
        "a" to listOf("á", "à", "ä", "â", "ã", "å"),
        "e" to listOf("é", "è", "ë", "ê"),
        "i" to listOf("í", "ì", "ï", "î"),
        "o" to listOf("ó", "ò", "ö", "ô", "õ"),
        "u" to listOf("ú", "ù", "ü", "û"),
        "n" to listOf("ñ"),
        "c" to listOf("ç"),
        "y" to listOf("ý", "ÿ"),
        "s" to listOf("ß"),
    )

    private val PUNCT = mapOf(
        "." to listOf(",", "?", "!", ":", ";", "'", "\"", "…"),
        "," to listOf(":", ";", "?", "!"),
        "?" to listOf("¿"),
        "!" to listOf("¡"),
        "-" to listOf("–", "—", "_"),
        "\$" to listOf("€", "£", "¥", "¢"),
        "'" to listOf("\"", "`"),
        "\"" to listOf("“", "”", "«", "»"),
    )

    private fun letter(c: String, digit: String? = null): Key {
        val alts = (ACCENTS[c] ?: emptyList()) + (if (digit != null) listOf(digit) else emptyList())
        return Key(c, alts = alts, hint = digit)
    }

    private fun sym(c: String) = Key(c, alts = PUNCT[c] ?: emptyList())

    private fun bottomRow(first: Key): List<Key> = listOf(
        first,
        sym(","),
        sym("."),
        Key("", Codes.SPACE, 4.1f),
        sym("?"),
        Key("↵", Codes.ENTER, 1.6f, Style.ACCENT),
    )

    fun build(page: Page): List<List<Key>> = when (page) {
        Page.LETTERS -> {
            val digits = "1234567890"
            listOf(
                "qwertyuiop".mapIndexed { i, ch -> letter(ch.toString(), digits[i].toString()) },
                "asdfghjkl".map { letter(it.toString()) } + Key("ñ"),
                listOf(Key("⇧", Codes.SHIFT, 1.5f, Style.FUNCTION)) +
                    "zxcvbnm".map { letter(it.toString()) } +
                    Key("⌫", Codes.DELETE, 1.5f, Style.FUNCTION),
                bottomRow(Key("123", Codes.SYMBOLS, 1.4f, Style.FUNCTION)),
            )
        }
        Page.SYMBOLS -> listOf(
            "1234567890".map { Key(it.toString()) },
            listOf("@", "#", "\$", "_", "&", "-", "+", "(", ")", "/").map { sym(it) },
            listOf(Key("=\\<", Codes.SYMBOLS2, 1.5f, Style.FUNCTION)) +
                listOf("*", "\"", "'", ":", ";", "!", "?").map { sym(it) } +
                Key("⌫", Codes.DELETE, 1.5f, Style.FUNCTION),
            bottomRow(Key("ABC", Codes.LETTERS, 1.4f, Style.FUNCTION)),
        )
        Page.SYMBOLS2 -> listOf(
            listOf("~", "`", "|", "•", "√", "π", "÷", "×", "¶", "°").map { Key(it) },
            listOf("£", "€", "¥", "¢", "^", "=", "{", "}", "\\", "%").map { Key(it) },
            listOf(Key("123", Codes.SYMBOLS, 1.5f, Style.FUNCTION)) +
                listOf("[", "]", "<", ">", "©", "®", "™").map { Key(it) } +
                Key("⌫", Codes.DELETE, 1.5f, Style.FUNCTION),
            bottomRow(Key("ABC", Codes.LETTERS, 1.4f, Style.FUNCTION)),
        )
    }

    /** Botones de la franja superior (de izquierda a derecha). */
    fun stripKeys(): List<Key> = listOf(
        Key("", Codes.EMOJI, style = Style.CHIP),
        Key("", Codes.CLIPBOARD, style = Style.CHIP),
        Key("", Codes.UNDO, style = Style.CHIP),
        Key("", Codes.REDO, style = Style.CHIP),
        Key("", Codes.SELECT_ALL, style = Style.CHIP),
        Key("", Codes.COPY, style = Style.CHIP),
        Key("", Codes.PASTE, style = Style.CHIP),
        Key("", Codes.CURSOR_LEFT, style = Style.CHIP),
        Key("", Codes.CURSOR_RIGHT, style = Style.CHIP),
        Key("", Codes.SETTINGS, style = Style.CHIP),
    )
}
