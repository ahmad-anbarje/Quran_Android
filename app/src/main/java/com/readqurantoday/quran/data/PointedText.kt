package com.readqurantoday.quran.data

// Marks the uthmanic_hafs font has no drawing for; each stands in a single ayah
private val UNDRAWN = charArrayOf('\u06E3', '\u06EB')

/** This pointed ayah as the uthmanic_hafs font spells it; null where the font cannot draw all of it. */
fun String.forHafsFont(): String? {
    if (indexOfAny(UNDRAWN) >= 0) return null
    // The font keeps the common sukun's code for the ring over a silent letter, and draws the sukun at its own
    return replace('\u0652', '\u06E1').replace('\u06DF', '\u0652')
}

// Words the plain text writes apart and the mushaf joins to the next: «يا أيها» is «يَـٰٓأَيُّهَا»
private val JOINED = setOf("يا", "ويا", "ها")

/** Where the words holding [len] letters from [at] of the folded text stand in the pointed one; null where the two cannot be paired. */
fun Ayahs.Ayah.pointedMatch(at: Int, len: Int): IntRange? {
    if (at < 0 || len <= 0) return null
    val plain = folded.split(' ')
    val shown = pointed.split(' ')
    val joins = when (plain.size - shown.size) {
        0 -> false
        plain.count { it in JOINED } -> true
        else -> return null
    }
    // A word's place in the pointed text: its own, less the joined words before it
    fun place(char: Int): Int {
        val word = folded.substring(0, char).count { it == ' ' }
        return if (joins) word - plain.take(word).count { it in JOINED } else word
    }
    fun start(word: Int) = shown.take(word).sumOf { it.length + 1 }
    val last = place(at + len - 1)
    return start(place(at)) until start(last) + shown[last].length
}
