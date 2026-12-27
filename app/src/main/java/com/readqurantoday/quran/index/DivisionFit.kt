package com.readqurantoday.quran.index

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.readqurantoday.quran.R
import com.readqurantoday.quran.ui.fillSurahTitle

/** How juz, hizb and page rows share their width, so that no name, juz or page number breaks in two. */
data class DivisionFit(
    // The surahs under the part's name rather than beside it
    val surahsUnder: Boolean,
    // The juz or page on a line of its own under the surahs
    val whereBelow: Boolean = false,
    // A quarter's pie over its page number rather than beside it
    val piesOver: Boolean = false
)

/** The widest a list writes of each thing its rows hold. */
class DivisionText(val titles: List<String>, val wheres: List<String>, val surahs: Set<Int>, val quarterPages: List<String>)

/** The fit for a list as wide as [list], from its widest [text]: one answer for all rows, tried out on the spare [row]. None before the list has a width. */
fun divisionFit(list: ViewGroup, row: DivisionAdapter.Row, text: DivisionText, surahsUnder: Boolean): DivisionFit? {
    val width = list.width - list.paddingLeft - list.paddingRight
    if (width <= 0) return null
    val res = list.resources
    row.itemView.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
    val room = row.nameArea.measuredWidth

    val gap = res.getDimension(R.dimen.part_surah_gap)
    val where = widest(row.where, text.wheres)
    val surah = widestSurah(list, text.surahs)
    val under = surahsUnder || widest(row.title, text.titles) + gap + surah + gap + where > room

    val chip = row.chips.first()
    val chipRoom = room / row.chips.size - res.getDimension(R.dimen.quarter_gap) - chip.paddingStart - chip.paddingEnd
    val chipNeeds = res.getDimension(R.dimen.quarter_icon) + chip.compoundDrawablePadding + widest(chip, text.quarterPages)
    return DivisionFit(under, whereBelow = under && surah + gap + where > room, piesOver = chipNeeds > chipRoom)
}

private fun widest(view: TextView, texts: List<String>) = texts.maxOfOrNull { view.paint.measureText(it) } ?: 0f

private fun widestSurah(list: ViewGroup, surahs: Set<Int>): Int {
    val title = LayoutInflater.from(list.context).inflate(R.layout.part_surah_title, list, false)
    return surahs.maxOfOrNull {
        fillSurahTitle(title, it, R.dimen.surah_title_row)
        title.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        title.measuredWidth
    } ?: 0
}
