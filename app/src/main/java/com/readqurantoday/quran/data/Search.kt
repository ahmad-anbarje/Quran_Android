package com.readqurantoday.quran.data

import com.readqurantoday.quran.R
import java.text.Normalizer

// A number offers both page and surah; words match names in Arabic without marks, or English
object Search {

    /** One row of the result list. */
    sealed interface Hit {
        /** A section title. */
        data class Head(val title: Int) : Hit

        /** Go straight to a page. */
        data class Page(val page: Int) : Hit

        /** A surah, shown as the index's usual row. */
        data class Name(val surah: Surahs.Surah) : Hit

        /** An ayah whose text carries the query, with where in the query it sat. */
        data class Verse(val ayah: Ayahs.Ayah, val at: Int, val len: Int) : Hit

        /** Nothing matched. */
        data object None : Hit
    }

    /* Both sets of Arabic digits, so ٤٨ and ۴۸ read as 48. */
    private fun digits(s: String) = buildString {
        for (c in s) append(
            when (c) {
                in '٠'..'٩' -> '0' + (c - '٠')
                in '۰'..'۹' -> '0' + (c - '۰')
                else -> c
            }
        )
    }

    // One spelling for letters readers do not distinguish; NFKC first undoes ligatures and joins typed hamza
    fun fold(s: String): String {
        // Most text is plain already, and normalising all 6236 ayahs is slow on an old phone
        val plain = if (Normalizer.isNormalized(s, Normalizer.Form.NFKC)) s else Normalizer.normalize(s, Normalizer.Form.NFKC)
        val out = StringBuilder(plain.length)
        for (c in plain) when (c) {
            // Some keyboards type hamza as a separate mark, so marks are dropped before matching
            in '\u064B'..'\u0655', '\u0670', '\u0640' -> Unit
            'آ', 'أ', 'إ', 'ٱ' -> out.append('ا')
            'ؤ' -> out.append('و')
            'ئ', 'ى' -> out.append('ي')
            'ة' -> out.append('ه')
            else -> out.append(c)
        }
        return out.toString().trim()
    }

    /** Ayahs holding [folded], each with its match marked. */
    fun verses(folded: String): List<Hit.Verse> = Ayahs.find(folded).map { f ->
        // Folding keeps positions, so matches can be marked; if lengths differ the row is left unmarked
        val at = if (f.ayah.folded.length == f.ayah.text.length) f.at else -1
        Hit.Verse(f.ayah, at, folded.length)
    }

    /** Rows for [raw]. An empty list means there is nothing to narrow: show the index. */
    fun plan(raw: String, all: List<Surahs.Surah>): List<Hit> {
        val q = digits(raw).trim()
        if (q.isBlank()) return emptyList()

        val hits = ArrayList<Hit>(8)

        // Page first: it is the finer place and the one a copied reference uses
        val n = q.toIntOrNull()
        if (n != null) {
            if (n in 1..Mushaf.PAGES) hits.add(Hit.Page(n))
            all.firstOrNull { it.id == n }?.let { hits.add(Hit.Name(it)) }
            if (hits.isNotEmpty()) hits.add(0, Hit.Head(R.string.search_jump))
            return hits.ifEmpty { listOf(Hit.None) }
        }

        val folded = fold(q)

        // A reference first: «البقرة 255», «سورة البقرة آية 43», "baqarah 255", "2:255"
        reference(folded, all)?.let { (surah, ayah) ->
            hits.add(Hit.Head(R.string.search_jump))
            if (ayah == null) hits.add(Hit.Name(surah))
            else Ayahs.of(surah.id, ayah)?.let { hits.add(Hit.Verse(it, -1, 0)) }
        }

        // Surah names before ayahs that merely contain the word
        val found = surahsNamed(q, all)
        if (found.isNotEmpty()) {
            hits.add(Hit.Head(R.string.search_surahs))
            for (s in found) hits.add(Hit.Name(s))
        }

        val verses = verses(folded)
        if (verses.isNotEmpty()) {
            hits.add(Hit.Head(R.string.search_ayahs))
            hits.addAll(verses)
        }

        return hits.ifEmpty { listOf(Hit.None) }
    }

    // --- references ---

    // A surah, by name or number, then an ayah's number, the word "ayah" between them or not, in either script
    private val referenceRule = Regex("""^(.*?)[\s:،,.\-]*(?:(?:ال)?ايه|ayah|aya|ayat|verse)?[\s:،,.\-]*(\d{1,3})$""")

    /** The surah and ayah [folded] points to, its digits already Latin; a null ayah when only «سورة» and a number were given. */
    private fun reference(folded: String, all: List<Surahs.Surah>): Pair<Surahs.Surah, Int?>? {
        val (named, number) = referenceRule.matchEntire(folded.lowercase())?.destructured ?: return null
        val n = number.toInt()
        val bare = surahWordAr.replace(surahWordEn.replace(named.trim(), ""), "").trim()
        // «سورة 2»: the surah of that number
        if (bare.isEmpty()) return if (named.isNotBlank()) all.firstOrNull { it.id == n }?.let { it to null } else null
        val surah = bare.toIntOrNull()?.let { id -> all.firstOrNull { it.id == id } }
            ?: surahsNamed(bare, all).firstOrNull().takeIf { notArabic.replace(bare, "").removePrefix("ال").isNotEmpty() || latinKey(bare).isNotEmpty() }
            ?: return null
        return if (n in 1..surah.ayahs) surah to n else null
    }

    // --- surah names ---

    // The word "surah" before a name, as readers type it in either script, and the Arabic article
    private val surahWordAr = Regex("^(سوره|سورت)\\s*")
    private val surahWordEn = Regex("^(surah|surat|sura|soorah)[\\s'-]*")
    private val articleEn = Regex("^a[a-z]{1,2}[\\s'’-]+")
    private val notArabic = Regex("[^ء-ي]")
    private val notLatin = Regex("[^a-z]")
    private val vowels = Regex("[aeiouy]")
    private val doubled = Regex("(.)\\1+")

    /** The surahs [typed] names, best first: by the Arabic name with or without «سورة» and «ال», or by a Latin spelling of it. */
    fun surahsNamed(typed: String, all: List<Surahs.Surah>): List<Surahs.Surah> {
        val folded = fold(typed)
        val afterWord = surahWordAr.replace(folded, "")
        val letters = notArabic.replace(afterWord, "")
        val arabic = letters.removePrefix("ال")
        val lower = surahWordEn.replace(typed.trim().lowercase(), "")
        val latin = latinKey(lower)
        // Only «سورة», "surah" or the article typed so far: every name it begins, so the list answers from the first letters
        val saidWord = afterWord.length < folded.length || lower.length < typed.trim().length
        val opening = letters.takeIf { arabic.isEmpty() && latin.isEmpty() && (it.isNotEmpty() || saidWord) }
        // "albakara" is "al" and the name; the article is only dropped where enough is left to be a name
        val bare = latinKey(articleEn.replace(lower, "")).takeIf { it.length >= MIN_BARE }
            ?: latinKey(lower.removePrefix("al")).takeIf { lower.startsWith("al") && it.length >= MIN_BARE }
        if (arabic.isEmpty() && latin.isEmpty() && opening == null) return emptyList()
        return all.mapNotNull { s -> rank(s, arabic, opening, listOfNotNull(latin.ifEmpty { null }, bare))?.let { s to it } }
            .sortedWith(compareBy({ it.second }, { it.first.id }))
            .map { it.first }
    }

    // How well a surah answers: 0 its very name, 1 a name begun, 2 a name contained, 3 the same consonants; null none
    private fun rank(s: Surahs.Surah, arabic: String, opening: String?, latin: List<String>): Int? {
        var best: Int? = null
        fun take(r: Int) { best = minOf(best ?: r, r) }
        if (opening != null && notArabic.replace(fold(s.name), "").startsWith(opening)) take(1)
        if (arabic.isNotEmpty()) {
            val name = arabicKey(s.name)
            when {
                name == arabic -> take(0)
                name.startsWith(arabic) -> take(1)
                name.contains(arabic) -> take(2)
            }
        }
        val names = listOf(latinKey(s.english), latinKey(articleEn.replace(s.english.lowercase(), "")))
        for (q in latin) for (name in names) when {
            name == q -> take(0)
            name.startsWith(q) -> take(1)
            name.contains(q) -> take(2)
        }
        latin.firstOrNull()?.let { q ->
            val bones = q.replace(vowels, "")
            if (bones.length >= MIN_BONES && names.any { it.replace(vowels, "").contains(bones) }) take(3)
        }
        return best
    }

    // An Arabic name as its letters alone, the article set aside
    private fun arabicKey(s: String): String = notArabic.replace(fold(s), "").removePrefix("ال")

    // A Latin spelling as it sounds: q and k alike, doubled letters once, no closing h
    private fun latinKey(s: String): String = notLatin.replace(s.lowercase(), "")
        .replace('q', 'k').replace("ee", "i").replace("oo", "u").replace("ou", "u")
        .replace(doubled, "$1")
        .removeSuffix("h")

    // Letters a name must keep once its article is dropped, and consonants a spelling needs to be matched by them alone
    private const val MIN_BARE = 4
    private const val MIN_BONES = 3
}
