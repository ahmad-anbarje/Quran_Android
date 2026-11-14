package com.readqurantoday.quran.share

import android.content.Context
import com.readqurantoday.quran.R
import com.readqurantoday.quran.data.AyahText
import com.readqurantoday.quran.data.Surahs

/** A run of one surah's ayahs, chosen to copy or share. */
data class AyahRange(val surah: Surahs.Surah, val from: Int, val to: Int) {

    /** Where the ayahs are from: "Surah Al-Baqarah · Ayahs 1–5", in the app's language. */
    fun reference(context: Context): String {
        val arabic = context.resources.configuration.locales[0].language == "ar"
        val name = if (arabic) surah.name else surah.english
        return if (from == to) context.getString(R.string.share_ref_one, name, numeral(from, arabic))
        else context.getString(R.string.share_ref_range, name, numeral(from, arabic), numeral(to, arabic))
    }

    /** The ayahs alone, each closed by its number, under the basmala where the surah's opening is among them; null until the text is loaded. */
    fun ayahs(): String? {
        val said = (from..to).map { a -> (AyahText.of(surah.id, a) ?: return null) + " $OPEN${numeral(a, true)}$CLOSE" }
        val basmala = if (from == 1) AyahText.basmala(surah.id) else null
        return listOfNotNull(basmala, said.joinToString(" ")).joinToString("\n")
    }

    /** The ayahs as text to send: the surah's name, then their words, and nothing after them. */
    fun text(context: Context): String? = ayahs()?.let { "${name(context)}\n$it" }

    // «سورة البقرة» / "Surah Al-Baqarah", in the app's language
    private fun name(context: Context): String {
        val arabic = context.resources.configuration.locales[0].language == "ar"
        return context.getString(R.string.surah_named, if (arabic) surah.name else surah.english)
    }

    private fun numeral(n: Int, arabic: Boolean): String =
        if (arabic) n.toString().map { '٠' + (it - '0') }.joinToString("") else n.toString()

    private companion object {
        // The ornate brackets an ayah's number is written in
        const val OPEN = "﴿"
        const val CLOSE = "﴾"
    }
}
