package com.readqurantoday.quran.settings

import android.app.Activity
import com.readqurantoday.quran.R
import com.readqurantoday.quran.data.loadWordTips
import com.readqurantoday.quran.ui.Choice
import com.readqurantoday.quran.ui.sheet

/** A language to read in: its tag, its own name for itself, and its name in English. */
data class Language(val tag: String, val native: String, val english: String)

/** The website's fourteen, in its order. */
val LANGUAGES = listOf(
    Language("ar", "العربية", "Arabic"),
    Language("en", "English", "English"),
    Language("ur", "اردو", "Urdu"),
    Language("id", "Bahasa Indonesia", "Indonesian"),
    Language("bn", "বাংলা", "Bengali"),
    Language("tr", "Türkçe", "Turkish"),
    Language("fr", "Français", "French"),
    Language("fa", "فارسی", "Persian"),
    Language("hi", "हिन्दी", "Hindi"),
    Language("ms", "Bahasa Melayu", "Malay"),
    Language("es", "Español", "Spanish"),
    Language("ru", "Русский", "Russian"),
    Language("de", "Deutsch", "German"),
    Language("zh", "中文", "Chinese")
)

/** The language read in now, by its own name: the one chosen, else the app's. */
fun languageName(activity: Activity): String {
    val tag = Settings.readerLanguage(activity) ?: Settings.language(activity)
    return LANGUAGES.firstOrNull { it.tag == tag }?.native.orEmpty()
}

/** A sheet of the languages. The one picked becomes the reader's, and [done] hears of it where the screen is not remade. */
fun Activity.pickLanguage(done: () -> Unit = {}) {
    val now = Settings.readerLanguage(this)
    val choices = LANGUAGES.map { Choice(it.native, if (it.english == it.native) "" else it.english, it.tag == now) }
    sheet(getString(R.string.choose_language), choices) { i ->
        readIn(LANGUAGES[i].tag)
        done()
    }
}

/** Takes [tag] as the language to read in, and loads the word readings in its script when they are shown. */
fun Activity.readIn(tag: String) {
    Settings.setReaderLanguage(this, tag)
    val app = applicationContext
    if (Settings.translit(app)) Thread { loadWordTips(app) }.start()
}
