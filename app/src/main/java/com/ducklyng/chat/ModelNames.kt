package com.ducklyng.chat

import java.util.Locale

/** Nombre legible de un modelo instalado: el nombre del archivo sin la extensión. */
object ModelNames {
    fun display(fileName: String): String =
        fileName.removeSuffix(".gguf").removeSuffix(".GGUF")
}

fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> String.format(Locale.getDefault(), "%.2f GB", bytes / 1_000_000_000.0)
    bytes >= 1_000_000L -> String.format(Locale.getDefault(), "%.0f MB", bytes / 1_000_000.0)
    else -> String.format(Locale.getDefault(), "%d KB", bytes / 1_000L)
}
