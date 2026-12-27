package com.readqurantoday.quran.index

import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.ViewGroup
import com.readqurantoday.quran.R
import com.readqurantoday.quran.data.Surahs
import com.readqurantoday.quran.ui.inArabic

/** How a surah row shares its width, so that every title keeps to one line on any phone, font size and language. */
data class SurahFit(val metaUnder: Boolean = false, val metaInLine: Boolean = false, val titleScale: Float = 1f)

/** The fit for a list as wide as [list], from its widest surahs: one answer for all rows, so they stay alike. None before the list has a width. */
fun surahFit(list: ViewGroup, surahs: List<Surahs.Surah>, names: Typeface?): SurahFit? {
    fun row(fit: SurahFit) = SurahRow(LayoutInflater.from(list.context).inflate(R.layout.item_surah, list, false), names, fit)
    val width = list.width - list.paddingLeft - list.paddingRight
    if (width <= 0) return null

    val beside = row(SurahFit())
    val titles = surahs.maxOf { beside.fill(it); beside.titleWidth() } + 2 // each glyph's width is rounded up when laid out
    val english = surahs.maxOf { beside.fill(it); beside.englishWidth() }
    val widestMeta = surahs.maxBy { beside.fill(it); beside.metaWidth() }
    beside.fill(widestMeta)
    // In Arabic the name has no English line under it, so the juz and pages always take that place
    if (!inArabic(list.resources) && maxOf(titles, english) <= beside.nameRoom(width)) return SurahFit()

    val room = row(SurahFit(metaUnder = true)).nameRoom(width)
    return SurahFit(metaUnder = true, metaInLine = beside.metaWidth() <= room, titleScale = minOf(1f, room / titles))
}
