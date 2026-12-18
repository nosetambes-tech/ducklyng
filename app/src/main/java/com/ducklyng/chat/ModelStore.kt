package com.ducklyng.chat

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Guarda los modelos .gguf en el almacenamiento privado de la app.
 * El modelo se consigue con [importFrom]: un archivo .gguf que la persona ya tiene en el teléfono.
 * La app no usa internet en ningún momento.
 */
class ModelStore(context: Context) {

    private val appContext = context.applicationContext
    private val dir: File = File(appContext.filesDir, "models").apply { mkdirs() }
    private val prefs = appContext.getSharedPreferences("ducklyng", Context.MODE_PRIVATE)

    var activeModelName: String?
        get() = prefs.getString(KEY_ACTIVE, null)
        set(value) {
            prefs.edit().putString(KEY_ACTIVE, value).apply()
        }

    fun installed(): List<File> =
        (dir.listFiles { f -> f.isFile && f.name.endsWith(".gguf", ignoreCase = true) } ?: emptyArray())
            .sortedBy { it.name.lowercase() }

    fun file(name: String): File = File(dir, name)

    fun activeModelFile(): File? {
        val name = activeModelName ?: return null
        val f = File(dir, name)
        return if (f.isFile) f else null
    }

    fun delete(name: String) {
        File(dir, name).delete()
        File(dir, "$name.part").delete()
        if (activeModelName == name) activeModelName = null
    }

    /** Copia un .gguf elegido por la persona (Documentos/Descargas/etc.) al almacenamiento de la app. */
    suspend fun importFrom(uri: Uri, onProgress: (done: Long, total: Long) -> Unit): File =
        withContext(Dispatchers.IO) {
            val resolver = appContext.contentResolver

            var name = "modelo.gguf"
            var size = -1L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (ni >= 0 && !c.isNull(ni)) name = c.getString(ni)
                        val si = c.getColumnIndex(OpenableColumns.SIZE)
                        if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                    }
                }

            name = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            if (!name.endsWith(".gguf", ignoreCase = true)) name += ".gguf"

            if (size > 0 && dir.usableSpace < size + SPACE_MARGIN) {
                throw IOException("No hay espacio suficiente (se necesitan ${formatBytes(size + SPACE_MARGIN)} libres).")
            }

            val target = File(dir, name)
            val part = File(dir, "$name.part")
            val input = resolver.openInputStream(uri) ?: throw IOException("No se pudo abrir el archivo.")
            try {
                input.use { src ->
                    FileOutputStream(part).use { out ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        var done = 0L
                        var lastReport = 0L
                        while (true) {
                            ensureActive()
                            val n = src.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            done += n
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastReport > 250) {
                                onProgress(done, size)
                                lastReport = now
                            }
                        }
                        onProgress(done, size)
                    }
                }
                commit(part, target)
            } catch (e: Exception) {
                part.delete()
                throw e
            }
        }

    private fun commit(part: File, target: File): File {
        if (!isGguf(part)) {
            part.delete()
            throw IOException("El archivo no es un modelo GGUF válido.")
        }
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) throw IOException("No se pudo guardar el modelo.")
        return target
    }

    private fun isGguf(file: File): Boolean = try {
        file.inputStream().use { s ->
            val magic = ByteArray(4)
            s.read(magic) == 4 && String(magic, Charsets.US_ASCII) == "GGUF"
        }
    } catch (e: IOException) {
        false
    }

    private companion object {
        const val KEY_ACTIVE = "active_model"
        const val BUFFER_SIZE = 256 * 1024
        const val SPACE_MARGIN = 100L * 1024 * 1024
    }
}
