package com.ducklyng.chat

import java.util.Locale

data class ModelInfo(
    val id: String,
    val name: String,
    val tagline: String,
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val recommended: Boolean = false,
)

object ModelCatalog {
    val models: List<ModelInfo> = listOf(
        ModelInfo(
            id = "gemma3-1b",
            name = "Gemma 3 1B",
            tagline = "Rápido y equilibrado. Buen español.",
            fileName = "gemma-3-1b-it-Q4_K_M.gguf",
            url = "https://huggingface.co/unsloth/gemma-3-1b-it-GGUF/resolve/main/gemma-3-1b-it-Q4_K_M.gguf",
            sizeBytes = 806_000_000L,
            recommended = true,
        ),
        ModelInfo(
            id = "llama32-1b",
            name = "Llama 3.2 1B",
            tagline = "Ligero y fluido.",
            fileName = "Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            url = "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            sizeBytes = 808_000_000L,
        ),
        ModelInfo(
            id = "qwen25-15b",
            name = "Qwen 2.5 1.5B",
            tagline = "Más inteligente, pero más lento.",
            fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
            url = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            sizeBytes = 1_120_000_000L,
        ),
        ModelInfo(
            id = "qwen25-05b",
            name = "Qwen 2.5 0.5B",
            tagline = "Ultraligero para teléfonos justos de memoria.",
            fileName = "Qwen2.5-0.5B-Instruct-Q4_K_M.gguf",
            url = "https://huggingface.co/bartowski/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/Qwen2.5-0.5B-Instruct-Q4_K_M.gguf",
            sizeBytes = 398_000_000L,
        ),
    )

    /** Nombre amigable para un archivo instalado; si no es del catálogo, el nombre del archivo sin extensión. */
    fun displayName(fileName: String): String =
        models.firstOrNull { it.fileName == fileName }?.name
            ?: fileName.removeSuffix(".gguf").removeSuffix(".GGUF")
}

fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> String.format(Locale.getDefault(), "%.2f GB", bytes / 1_000_000_000.0)
    bytes >= 1_000_000L -> String.format(Locale.getDefault(), "%.0f MB", bytes / 1_000_000.0)
    else -> String.format(Locale.getDefault(), "%d KB", bytes / 1_000L)
}
