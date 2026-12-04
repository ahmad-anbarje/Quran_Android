package com.readqurantoday.quran.data

import android.content.Context
import com.readqurantoday.quran.settings.Settings

/** One line a word for every ayah, lined up with the mushaf's own word count per ayah, read from an asset of "surah:ayah⇥w|w|…". */
class WordList(private val asset: String) {

    private val words = HashMap<Int, List<String>>(6300)

    @Volatile
    var ready = false
        private set

    /** Reads the asset once. Run off the main thread. */
    @Synchronized
    fun load(context: Context) {
        if (ready) return
        try {
            context.applicationContext.assets.open(asset).bufferedReader(Charsets.UTF_8).useLines { lines ->
                for (line in lines) {
                    val colon = line.indexOf(':')
                    val tab = line.indexOf('\t')
                    if (colon <= 0 || tab <= colon) continue
                    val surah = line.substring(0, colon).toIntOrNull() ?: continue
                    val ayah = line.substring(colon + 1, tab).toIntOrNull() ?: continue
                    words[ayahKey(surah, ayah)] = line.substring(tab + 1).split('|')
                }
            }
        } catch (_: Exception) {
            words.clear()
        }
        ready = true
    }

    /** One word's line; [word] counts from 0 as the page does. Null until loaded. */
    fun of(surah: Int, ayah: Int, word: Int): String? =
        if (ready) words[ayahKey(surah, ayah)]?.getOrNull(word) else null
}

// Word by word in Latin letters (Quran.com), and in Devanagari made from the pointed text (both from Quran_Data)
private val latinReading = WordList("data/translit.txt")
private val hindiReading = WordList("data/translit-hi.txt")

/** How the words sound, in the script of the language chosen to read in: Devanagari for Hindi, else Latin letters. */
fun wordReading(context: Context): WordList =
    if (Settings.readerLanguage(context) == "hi") hindiReading else latinReading
