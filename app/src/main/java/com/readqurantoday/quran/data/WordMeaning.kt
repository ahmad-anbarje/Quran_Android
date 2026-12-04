package com.readqurantoday.quran.data

import android.content.Context
import android.os.SystemClock
import com.readqurantoday.quran.settings.Settings
import org.json.JSONArray
import java.util.concurrent.ConcurrentHashMap

/**
 * What each word means, shown under its transliteration, as the website shows it: in English, kept in the app, or in
 * the language of the translation chosen where the site has its words too, fetched a surah at a time and kept.
 */
object WordMeaning {

    val english = WordList("data/word-meaning.txt")

    // The languages the site has word meanings in besides English
    private val LANGS = setOf("ur", "id", "bn", "tr", "fa", "hi")
    // As Quran_Data's tools/build_word_lists.py: a printed slot the recitation counts as two words, by ayah
    private val PAIRS = mapOf(ayahKey(2, 181) to 2, ayahKey(8, 6) to 3, ayahKey(13, 37) to 7)

    private val other = ConcurrentHashMap<String, List<List<String>>>()
    // When each surah's words were last asked for, so a page redrawn offline is not a request each time
    private val asked = ConcurrentHashMap<String, Long>()
    private const val RETRY_MS = 30_000L

    /** Heard when a surah's words arrive in another language, so the word marked can show them. */
    var arrived: (() -> Unit)? = null

    /** The meaning of [word] of [surah]:[ayah], counted from 0; English until the chosen language's arrives. */
    fun of(context: Context, surah: Int, ayah: Int, word: Int): String? =
        surahWords(context, surah)?.getOrNull(ayah - 1)?.getOrNull(word) ?: english.of(surah, ayah, word)

    /** Starts reading [surah]'s words in the chosen language, so they are there before a word is lit. */
    fun prepare(context: Context, surah: Int) {
        surahWords(context, surah)
    }

    // The surah's words in the chosen language when they are in memory; asked for from the phone or the site when not
    private fun surahWords(context: Context, surah: Int): List<List<String>>? {
        // Before the list of translations has come, the language chosen in the app stands for the translation's
        val lang = if (Meanings.list.isEmpty()) Settings.readerLanguage(context) ?: Meanings.first.lang
            else Meanings.chosen(context, Meanings.list).lang
        if (lang !in LANGS) return null
        val name = "meaning/$lang/$surah.json"
        other[name]?.let { return it }
        if (due(name)) Meanings.kept(context, name, { read(surah, it) }) { got ->
            if (got != null) {
                other[name] = got
                arrived?.invoke()
            }
        }
        return null
    }

    // Not asked for yet, or long enough ago that a lost connection may be back
    private fun due(name: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        val last = asked[name]
        if (last != null && now - last < RETRY_MS) return false
        asked[name] = now
        return true
    }

    // A surah's words by ayah, each split slot's meaning on both its words
    private fun read(surah: Int, json: String): List<List<String>>? = try {
        val all = JSONArray(json)
        List(all.length()) { a ->
            val ayah = all.getJSONArray(a)
            val words = List(ayah.length()) { ayah.getString(it) }
            PAIRS[ayahKey(surah, a + 1)]?.let { w -> words.take(w + 1) + words.drop(w) } ?: words
        }
    } catch (_: Exception) {
        null
    }
}

/** The word label's lines: how each word sounds and what it means. Run off the main thread. */
fun loadWordTips(context: Context) {
    wordReading(context).load(context)
    WordMeaning.english.load(context)
}
