package com.ducklyng.keyboard

import android.content.Context
import org.json.JSONArray

/**
 * Historial de lo copiado mientras el teclado está activo (Android no deja leer el pasado del portapapeles).
 * Se guarda solo en el teléfono: máximo [MAX] elementos sin fijar, más los que fijes con el pin.
 * Se puede borrar o apagar en los ajustes.
 */
object ClipHistory {
    private const val FILE = "keyboard_prefs"
    private const val KEY = "clips"
    private const val KEY_PINS = "clip_pins"
    private const val MAX = 30
    private const val MAX_LEN = 4000

    private var cache: MutableList<String>? = null
    private var pinCache: MutableSet<String>? = null

    private fun readArray(c: Context, key: String): List<String> {
        val out = mutableListOf<String>()
        try {
            val arr = JSONArray(c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(key, "[]"))
            for (i in 0 until arr.length()) out.add(arr.getString(i))
        } catch (e: Exception) {
            // historial dañado: se empieza de cero
        }
        return out
    }

    private fun load(c: Context): MutableList<String> =
        cache ?: readArray(c, KEY).toMutableList().also { cache = it }

    private fun loadPins(c: Context): MutableSet<String> =
        pinCache ?: readArray(c, KEY_PINS).toMutableSet().also { pinCache = it }

    private fun save(c: Context) {
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putString(KEY, JSONArray(load(c)).toString())
            .putString(KEY_PINS, JSONArray(loadPins(c).toList()).toString())
            .apply()
    }

    /** Primero los fijados, luego el resto del más nuevo al más viejo. */
    fun all(c: Context): List<Pair<String, Boolean>> {
        val pins = loadPins(c)
        val list = load(c)
        return list.filter { it in pins }.map { it to true } + list.filter { it !in pins }.map { it to false }
    }

    fun add(c: Context, text: String) {
        if (text.isBlank() || text.length > MAX_LEN) return
        val list = load(c)
        val pins = loadPins(c)
        list.remove(text)
        list.add(0, text)
        var i = list.size - 1
        var unpinned = list.count { it !in pins }
        while (unpinned > MAX && i >= 0) {
            if (list[i] !in pins) {
                list.removeAt(i)
                unpinned--
            }
            i--
        }
        save(c)
    }

    fun setPinned(c: Context, text: String, pinned: Boolean) {
        val pins = loadPins(c)
        if (pinned) pins.add(text) else pins.remove(text)
        save(c)
    }

    fun remove(c: Context, text: String) {
        val list = load(c)
        val pins = loadPins(c)
        if (list.remove(text) or pins.remove(text)) save(c)
    }

    /** Borra todo, incluidos los fijados. */
    fun clear(c: Context) {
        load(c).clear()
        loadPins(c).clear()
        save(c)
    }
}
