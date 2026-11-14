package com.readqurantoday.quran.data

import android.content.Context

/** Opening ayah/word state for each page, built by walking all 604 pages once. */
object Ayat {

    private val atSurah = IntArray(Mushaf.PAGES + 2)
    private val atAyah = IntArray(Mushaf.PAGES + 2)
    private val atWord = IntArray(Mushaf.PAGES + 2)

    private val opensOn = HashMap<Int, Int>(6300)

    @Volatile
    var ready = false
        private set

    /** Walk all 604 pages once (~78 000 words). Run off the main thread. */
    @Synchronized
    fun build(context: Context) {
        if (ready) return
        Mushaf.load(context.applicationContext)

        var s = 0
        var v = 0
        var w = 0

        for (p in 1..Mushaf.PAGES) {
            // A page that opens with a surah's title starts at that surah, not one past the last ayah of the one before
            val opening = Mushaf.lines(p).firstOrNull { it.kind == "surah" || it.kind == "ayah" }
            val opensSurah = opening != null && opening.kind == "surah" && opening.surah > 0
            atSurah[p] = if (opening != null && opensSurah) opening.surah else s
            atAyah[p] = if (opensSurah) 1 else v
            atWord[p] = if (opensSurah) 0 else w

            val marks = Mushaf.marksOn(p)
            for (line in Mushaf.lines(p)) {
                if (line.kind == "surah") {
                    s = line.surah
                    v = 1
                    w = 0
                }
                if (line.kind != "ayah") continue

                for (parts in line.words) {
                    val word = parts.joinToString(" ")
                    if (marks.contains(word)) {
                        v++
                        w = 0
                    } else {
                        if (w == 0) opensOn.getOrPut(ayahKey(s, v)) { p }
                        w++
                    }
                }
            }
        }
        Mushaf.keepOnly(1..2)
        ready = true
    }

    fun surahAt(page: Int) = atSurah.getOrElse(page) { 0 }
    fun ayahAt(page: Int) = atAyah.getOrElse(page) { 0 }
    fun wordAt(page: Int) = atWord.getOrElse(page) { 0 }

    /** The page this ayah opens on, or 0 if not yet known. */
    fun pageOf(surah: Int, ayah: Int) = opensOn[ayahKey(surah, ayah)] ?: 0
}

/** One number for an ayah, its surah's above any ayah's, to key maps and tell ayahs apart. */
fun ayahKey(surah: Int, ayah: Int) = surah * 1000 + ayah
