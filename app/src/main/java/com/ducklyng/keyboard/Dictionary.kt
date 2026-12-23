package com.ducklyng.keyboard

import android.content.Context
import org.json.JSONObject

/**
 * Diccionario en español sin internet: lista de palabras por frecuencia (assets/es_words.txt),
 * más las palabras que aprendes al escribir (solo en el teléfono). Da sugerencias por prefijo
 * y correcciones de una letra (por ejemplo «kasa» → «casa»).
 */
object Dictionary {
    private const val FILE = "keyboard_prefs"
    private const val LEARNED = "learned"
    private const val MAX_LEARNED = 3000

    @Volatile var ready = false
        private set
    private var started = false

    private var words: Array<String> = emptyArray()
    private var sortedNorm: Array<String> = emptyArray()
    private var sortedRank: IntArray = IntArray(0)
    private val normBest = HashMap<String, Int>()
    private val known = HashSet<String>()

    private var learned: MutableMap<String, Int>? = null

    fun load(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        Thread {
            try {
                val list = ArrayList<String>(41000)
                app.assets.open("es_words.txt").bufferedReader().useLines { seq ->
                    for (l in seq) if (l.isNotEmpty()) list.add(l)
                }
                val norm = Array(list.size) { fold(list[it]) }
                val order = (0 until list.size).sortedBy { norm[it] }
                val sn = Array(list.size) { norm[order[it]] }
                val sr = IntArray(list.size) { order[it] }
                val best = HashMap<String, Int>(list.size * 2)
                for (i in list.indices) if (!best.containsKey(norm[i])) best[norm[i]] = i
                words = list.toTypedArray()
                sortedNorm = sn
                sortedRank = sr
                normBest.putAll(best)
                known.addAll(list)
                ready = true
            } catch (e: Exception) {
                started = false
            }
        }.start()
    }

    fun fold(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s.lowercase()) {
            sb.append(
                when (ch) {
                    'á' -> 'a'; 'é' -> 'e'; 'í' -> 'i'; 'ó' -> 'o'; 'ú' -> 'u'; 'ü' -> 'u'; 'ñ' -> 'n'
                    else -> ch
                },
            )
        }
        return sb.toString()
    }

    private fun learnedMap(c: Context): MutableMap<String, Int> {
        learned?.let { return it }
        val m = HashMap<String, Int>()
        try {
            val o = JSONObject(c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(LEARNED, "{}"))
            for (k in o.keys()) m[k] = o.getInt(k)
        } catch (e: Exception) {
            // datos dañados: se empieza de cero
        }
        learned = m
        return m
    }

    private fun saveLearned(c: Context) {
        val m = learnedMap(c)
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(LEARNED, JSONObject(m as Map<*, *>).toString()).apply()
    }

    /** Anota una palabra que escribiste. Solo se guardan las que no están en el diccionario. */
    fun learn(c: Context, word: String) {
        val w = word.lowercase()
        if (w.length < 3 || w.length > 20 || !w.all { it.isLetter() }) return
        if (ready && w in known) return
        val m = learnedMap(c)
        m[w] = (m[w] ?: 0) + 1
        if (m.size > MAX_LEARNED) {
            val drop = m.entries.sortedBy { it.value }.take(m.size - MAX_LEARNED).map { it.key }
            for (k in drop) m.remove(k)
        }
        saveLearned(c)
    }

    fun clearLearned(c: Context) {
        learnedMap(c).clear()
        saveLearned(c)
    }

    fun learnedCount(c: Context) = learnedMap(c).size

    /** Hasta [limit] sugerencias para la palabra que se está escribiendo, la mejor primero. */
    fun suggest(c: Context, typed: String, limit: Int = 3): List<String> {
        if (!ready) return emptyList()
        val p = fold(typed)
        if (p.isEmpty() || p.length > 20) return emptyList()
        val lower = typed.lowercase()
        val scored = HashMap<String, Double>()

        // palabras aprendidas (si las usaste al menos 2 veces)
        for ((w, n) in learnedMap(c)) {
            if (n >= 2 && fold(w).startsWith(p)) scored[w] = 200.0 - minOf(n, 100)
        }

        // completar por prefijo
        var lo = 0
        var hi = sortedNorm.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (sortedNorm[mid] < p) lo = mid + 1 else hi = mid
        }
        var i = lo
        val top = IntArray(limit) { Int.MAX_VALUE }
        while (i < sortedNorm.size && sortedNorm[i].startsWith(p)) {
            val r = sortedRank[i]
            if (r < top[limit - 1]) {
                var j = limit - 1
                while (j > 0 && top[j - 1] > r) {
                    top[j] = top[j - 1]
                    j--
                }
                top[j] = r
            }
            i++
        }
        for (r in top) if (r != Int.MAX_VALUE) scored.putIfAbsent(words[r], r.toDouble())

        // correcciones de una letra (solo si lo escrito no es una palabra conocida)
        val isKnown = lower in known
        if (!isKnown && p.length in 2..18) {
            for (cand in edits(p)) {
                val r = normBest[cand] ?: continue
                val w = words[r]
                val s = if (p.length >= 2) r / 3.0 else r + 100000.0
                val old = scored[w]
                if (old == null || s < old) scored[w] = s
            }
        }
        return scored.entries.sortedBy { it.value }.map { it.key }.distinct().take(limit)
    }

    private const val ABC = "abcdefghijklmnopqrstuvwxyz"

    private fun edits(w: String): Sequence<String> = sequence {
        val n = w.length
        for (i in 0 until n) yield(w.removeRange(i, i + 1))
        for (i in 0 until n - 1) yield(w.substring(0, i) + w[i + 1] + w[i] + w.substring(i + 2))
        for (i in 0 until n) for (ch in ABC) if (ch != w[i]) yield(w.substring(0, i) + ch + w.substring(i + 1))
        for (i in 0..n) for (ch in ABC) yield(w.substring(0, i) + ch + w.substring(i))
    }
}
