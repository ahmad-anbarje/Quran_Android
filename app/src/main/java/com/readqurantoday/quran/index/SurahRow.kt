package com.readqurantoday.quran.index

import android.graphics.Paint
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.readqurantoday.quran.R
import com.readqurantoday.quran.data.Mushaf
import com.readqurantoday.quran.data.Surahs
import com.readqurantoday.quran.ui.called
import com.readqurantoday.quran.ui.figures
import com.readqurantoday.quran.ui.fullSp
import com.readqurantoday.quran.ui.growStar
import com.readqurantoday.quran.ui.inArabic
import com.readqurantoday.quran.ui.juzOfSurah
import com.readqurantoday.quran.ui.pageNamed
import com.readqurantoday.quran.ui.starNumber

/** ViewHolder for the surah list; [fit] is how its rows share the list's width, the same for all of them. */
class SurahRow(v: View, names: Typeface?, fit: SurahFit) : RecyclerView.ViewHolder(v) {

    val num: TextView  = v.findViewById(R.id.num)
    val word: TextView = v.findViewById(R.id.word)
    val name: TextView = v.findViewById(R.id.name)
    private val english: TextView = v.findViewById(R.id.english)
    private val metaJuz: TextView = v.findViewById(R.id.meta_juz)
    private val metaPages: TextView = v.findViewById(R.id.meta_pages)

    /* Containers are the click targets. */
    val playBtn: View = v.findViewById(R.id.btn_play)
    val reciterBtn: View = v.findViewById(R.id.btn_reciter)
    val playButton = PlayButton(v)
    val divider: View = v.findViewById(R.id.divider)

    fun fill(s: Surahs.Surah) {
        val res = itemView.resources
        num.starNumber(s.id)
        name.text = String(Character.toChars(Mushaf.nameCode(s.id)))
        name.contentDescription = res.getString(R.string.surah_named, s.called(res))

        english.text = res.getString(R.string.surah_english, s.english)

        // Where it lies: its juz, then the pages it spans
        val juz = juzOfSurah(s, res)
        val pages = if (s.from == s.to) pageNamed(s.from, res)
            else res.getString(R.string.pages_range, figures(s.from, res), figures(s.to, res))
        // The juz is for finding your way, so it takes the accent
        metaJuz.text = juz
        metaPages.text = pages
    }

    init {
        for (t in listOf(word, name)) {
            t.typeface = names
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, v.resources.fullSp(R.dimen.surah_title) * fit.titleScale)
            /* No hinting: same treatment as the page glyphs. */
            t.paint.hinting = Paint.HINTING_OFF
            t.paint.isLinearText = true
        }
        word.text = String(Character.toChars(Mushaf.SURAH_WORD))
        /* One title to a screen reader, not two glyph runs. */
        word.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        num.growStar()
        // An Arabic reader has the name already
        if (inArabic(v.resources)) english.visibility = View.GONE
        if (fit.metaUnder) metaUnder(v, fit.metaInLine)
    }

    /** The room the name has in a row [width] wide. */
    fun nameRoom(width: Int): Int {
        itemView.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        return itemView.findViewById<View>(R.id.name_area).measuredWidth
    }

    fun titleWidth() = word.paint.measureText(word.text.toString()) + name.paint.measureText(name.text.toString()) +
        (name.layoutParams as ViewGroup.MarginLayoutParams).marginStart

    fun englishWidth() = english.paint.measureText(english.text.toString())

    fun metaWidth() = metaJuz.paint.measureText(metaJuz.text.toString()) + metaPages.paint.measureText(metaPages.text.toString()) +
        itemView.resources.getDimension(R.dimen.meta_line_gap)

    // The juz and pages under the name, side by side where they fit; the English name may then take two lines
    private fun metaUnder(v: View, inLine: Boolean) {
        val meta = v.findViewById<LinearLayout>(R.id.meta)
        (meta.parent as ViewGroup).removeView(meta)
        meta.gravity = Gravity.START
        if (inLine) {
            meta.orientation = LinearLayout.HORIZONTAL
            metaPages.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = v.resources.getDimensionPixelSize(R.dimen.meta_line_gap)
            }
        }
        v.findViewById<LinearLayout>(R.id.name_area).addView(meta, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = v.resources.getDimensionPixelSize(R.dimen.meta_stack_gap)
        })
        english.maxLines = 2
    }
}
