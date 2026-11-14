package com.readqurantoday.quran.data

import android.content.Context

/** The pointed Uthmani text (Tanzil, unchanged), for copying and sharing: the search's copy carries no marks. */
object AyahText {

    private const val ASSET = "data/quran-uthmani.txt"

    // The basmala's words, at the head of every surah's first line but at-Tawbah's
    private const val BASMALA_WORDS = 4
    private const val FATIHAH = 1
    private const val TAWBAH = 9

    @Volatile
    private var bySurah: List<List<String>> = emptyList()

    /** Reads the asset once; false when it cannot be read. Run off the main thread, with the surahs loaded. */
    @Synchronized
    fun load(context: Context): Boolean {
        if (bySurah.isNotEmpty()) return true
        val lines = try {
            context.applicationContext.assets.open(ASSET).use { it.bufferedReader(Charsets.UTF_8).readLines() }
        } catch (_: Exception) {
            return false
        }.map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }

        // The file carries no surah numbers, so its lines are dealt out by each surah's count
        val surahs = Surahs.list()
        if (lines.size != surahs.sumOf { it.ayahs }) return false
        var at = 0
        bySurah = surahs.map { s -> lines.subList(at, at + s.ayahs).also { at += s.ayahs } }
        return true
    }

    // The file sets the basmala on the front of a surah's first ayah; it is an ayah only in al-Fatihah
    private fun opensWithBasmala(surah: Int) = surah != FATIHAH && surah != TAWBAH

    /** The basmala [surah] opens with, apart from its first ayah as the mushaf prints it; null where it has none of its own. */
    fun basmala(surah: Int): String? {
        if (!opensWithBasmala(surah)) return null
        return bySurah.getOrNull(surah - 1)?.firstOrNull()?.split(' ')?.take(BASMALA_WORDS)?.joinToString(" ")
    }

    /** Ayah [ayah] of [surah], once loaded. */
    fun of(surah: Int, ayah: Int): String? {
        val line = bySurah.getOrNull(surah - 1)?.getOrNull(ayah - 1) ?: return null
        return if (ayah == 1 && opensWithBasmala(surah)) line.split(' ').drop(BASMALA_WORDS).joinToString(" ") else line
    }
}
