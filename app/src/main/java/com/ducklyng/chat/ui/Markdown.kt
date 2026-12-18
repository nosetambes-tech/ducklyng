package com.ducklyng.chat.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/**
 * Markdown mínimo para que las respuestas del modelo se vean limpias:
 * **negrita**, `código`, viñetas (* y -) y títulos (#).
 */
fun markdownLite(src: String): AnnotatedString = buildAnnotatedString {
    val lines = src.split("\n")
    lines.forEachIndexed { index, raw ->
        var line = raw
        var heading = false
        val trimmed = raw.trimStart()
        val hashes = trimmed.takeWhile { it == '#' }
        if (hashes.isNotEmpty() && hashes.length <= 6 && trimmed.getOrNull(hashes.length) == ' ') {
            heading = true
            line = trimmed.substring(hashes.length + 1)
        } else if (trimmed.startsWith("* ") || trimmed.startsWith("- ")) {
            line = "• " + trimmed.substring(2)
        }

        if (heading) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { appendInline(line) }
        } else {
            appendInline(line)
        }
        if (index < lines.lastIndex) append("\n")
    }
}

private fun AnnotatedString.Builder.appendInline(line: String) {
    var i = 0
    while (i < line.length) {
        if (line.startsWith("**", i)) {
            val end = line.indexOf("**", i + 2)
            if (end > i + 2) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(line.substring(i + 2, end)) }
                i = end + 2
                continue
            }
        }
        if (line[i] == '`') {
            val end = line.indexOf('`', i + 1)
            if (end > i + 1) {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(line.substring(i + 1, end)) }
                i = end + 1
                continue
            }
        }
        append(line[i])
        i++
    }
}
