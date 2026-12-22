package com.readqurantoday.quran.data

import android.content.Context

// Two copies of the text (Tanzil): the plain one is matched against typed letters, the pointed one is shown
object Ayahs {

    private const val PLAIN = "data/quran-simple.txt"
    private const val POINTED = "data/quran-uthmani.txt"

    /** How many hits are worth showing. Past this the list is a wall, not an answer. */
    const val LIMIT = 60

    /** The shortest query searched at all. One letter is in nearly every ayah. */
    const val FLOOR = 2

    // Shorter queries match only where a word begins, or they match inside too many longer words
    private const val LOOSE_FROM = 3

    class Ayah(
        val surah: Int,
        val ayah: Int,
        /** As the mushaf writes it, spelt for the uthmanic_hafs font. */
        val pointed: String,
        /** The plain text folded, so a query can be matched without re-folding 6236 lines. */
        val folded: String
    )

    @Volatile
    private var all: List<Ayah> = emptyList()

    @Volatile
    var ready = false
        private set

    /** Reads the asset if it is there. Run off the main thread. */
    @Synchronized
    fun load(context: Context) {
        if (ready) return
        val plain = lines(context, PLAIN)
        val pointed = lines(context, POINTED)

        val read = ArrayList<Ayah>(plain.size)
        for ((i, line) in plain.withIndex()) {
            val (surah, ayah, text) = line.split('|', limit = 3)
            // Both copies run in the mushaf's order; without the pointed one the plain text is shown
            val shown = if (pointed.size == plain.size) pointed[i].forHafsFont() else null
            read.add(Ayah(surah.toInt(), ayah.toInt(), shown ?: text, Search.fold(text)))
        }
        all = read
        ready = true
    }

    // An asset's ayahs, its licence comments left out; none when it cannot be read, and every other answer still stands
    private fun lines(context: Context, asset: String): List<String> = try {
        context.applicationContext.assets.open(asset).use { it.bufferedReader(Charsets.UTF_8).readLines() }
            .map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
    } catch (_: Exception) {
        emptyList()
    }

    /** Ayah [ayah] of [surah], once the text has loaded. */
    fun of(surah: Int, ayah: Int): Ayah? = if (ready) all.firstOrNull { it.surah == surah && it.ayah == ayah } else null

    /** An ayah that matched, and where in its folded text the match begins. */
    data class Found(val ayah: Ayah, val at: Int)

    // Matches that open a word come before ones buried inside a word
    fun find(folded: String): List<Found> {
        if (folded.length < FLOOR || all.isEmpty()) return emptyList()
        val starts = folded.length < LOOSE_FROM

        val opens = ArrayList<Found>(LIMIT)
        val buried = ArrayList<Found>(LIMIT)

        for (a in all) {
            val at = firstMatch(a.folded, folded, starts)
            if (at < 0) continue
            if (opensWord(a.folded, at)) opens.add(Found(a, at)) else buried.add(Found(a, at))
            if (opens.size >= LIMIT) break
        }

        if (opens.size >= LIMIT) return opens
        return opens + buried.take(LIMIT - opens.size)
    }

    // Prefers a word-opening match so the row marks the word that was meant; [starts] takes no other
    private fun firstMatch(text: String, q: String, starts: Boolean): Int {
        var from = 0
        var buried = -1
        while (true) {
            val at = text.indexOf(q, from)
            if (at < 0) return if (starts) -1 else buried
            if (opensWord(text, at)) return at
            if (!starts && buried < 0) buried = at
            from = at + 1
        }
    }

    private fun opensWord(text: String, at: Int) = at == 0 || text[at - 1] == ' '

}
