package com.readqurantoday.quran.settings

import android.app.Activity
import android.app.Dialog
import android.widget.LinearLayout
import android.widget.TextView
import com.readqurantoday.quran.R
import com.readqurantoday.quran.data.loadWordTips
import com.readqurantoday.quran.ui.raise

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

/** A sheet of the languages, as tiles. The one picked becomes the reader's, and [done] hears of it where the screen is not remade. */
fun Activity.pickLanguage(done: () -> Unit = {}) {
    val dialog = Dialog(this, R.style.SheetDialog)
    val view = layoutInflater.inflate(R.layout.part_sheet, null)
    view.findViewById<TextView>(R.id.sheet_title).setText(R.string.choose_language)
    val rows = view.findViewById<LinearLayout>(R.id.sheet_rows)
    val margin = resources.getDimensionPixelSize(R.dimen.sheet_margin)
    rows.setPadding(margin, 0, margin, 0)
    languageTiles(rows, Settings.language(this), resources.getDimensionPixelSize(R.dimen.language_tile_row)) { tag ->
        dialog.dismiss()
        readIn(tag)
        done()
    }
    raise(dialog, view)
}

/** Takes [tag] as the language to read in, and loads the word readings in its script when they are shown. */
fun Activity.readIn(tag: String) {
    Settings.setReaderLanguage(this, tag)
    val app = applicationContext
    if (Settings.translit(app)) Thread { loadWordTips(app) }.start()
}
