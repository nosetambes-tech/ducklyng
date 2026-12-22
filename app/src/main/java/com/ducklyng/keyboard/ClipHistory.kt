package com.ducklyng.keyboard

import android.content.Context
import org.json.JSONArray

/**
 * Historial de lo copiado mientras el teclado está activo (Android no deja leer el pasado del portapapeles).
 * Se guarda solo en el teléfono, máximo [MAX] elementos, y se puede borrar o apagar en los ajustes.
 */
object ClipHistory {
    private const val FILE = "keyboard_prefs"
    private const val KEY = "clips"
    private const val MAX = 30
    private const val MAX_LEN = 4000

    private var cache: MutableList<String>? = null

    private fun load(c: Context): MutableList<String> {
        cache?.let { return it }
        val list = mutableListOf<String>()
        try {
            val arr = JSONArray(c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "[]"))
            for (i in 0 until arr.length()) list.add(arr.getString(i))
        } catch (e: Exception) {
            // historial dañado: se empieza de cero
        }
        cache = list
        return list
    }

    private fun save(c: Context, list: List<String>) {
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, JSONArray(list).toString()).apply()
    }

    fun all(c: Context): List<String> = load(c).toList()

    fun add(c: Context, text: String) {
        if (text.isBlank() || text.length > MAX_LEN) return
        val list = load(c)
        list.remove(text)
        list.add(0, text)
        while (list.size > MAX) list.removeAt(list.size - 1)
        save(c, list)
    }

    fun remove(c: Context, text: String) {
        val list = load(c)
        if (list.remove(text)) save(c, list)
    }

    fun clear(c: Context) {
        load(c).clear()
        save(c, emptyList())
    }
}
