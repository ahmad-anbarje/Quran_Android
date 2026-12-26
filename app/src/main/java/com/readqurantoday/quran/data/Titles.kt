package com.readqurantoday.quran.data

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.os.Build

/** The mushaf's printed surah titles, one glyph each: the font [ttf], and its glyph numbers and widths in [table]. */
class Titles(private val ttf: String, private val table: String) {

    private var glyphs: Book.Glyphs? = null
    private var font: Font? = null
    private var family: Typeface? = null

    @Synchronized
    fun glyphs(context: Context): Book.Glyphs? = glyphs ?: readGlyphs(context, table).also { glyphs = it }

    @Synchronized
    fun face(context: Context): Font? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return font ?: try {
            Font.Builder(context.assets, ttf).build()
        } catch (_: Exception) {
            null
        }.also { font = it }
    }

    @Synchronized
    fun typeface(context: Context): Typeface? = family ?: try {
        Typeface.createFromAsset(context.assets, ttf)
    } catch (_: RuntimeException) {
        null
    }.also { family = it }

    /** Surah [surah]'s width per unit of type size; 0 where the font is missing. */
    fun width(context: Context, surah: Int): Float =
        glyphs(context)?.let { it.advance(code(surah)) / it.upem } ?: 0f

    companion object {
        /** Surah N's title in either font. */
        fun code(surah: Int): Int = 0xF100 + surah - 1

        /** The titles' full height with their marks, in ems, and how far its middle stands above the baseline. */
        const val TALL = 1.54f
        const val RISE = 0.2f
    }
}
