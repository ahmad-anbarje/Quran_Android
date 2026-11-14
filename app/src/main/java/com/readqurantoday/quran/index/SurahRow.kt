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
import com.readqurantoday.quran.ui.figures
import com.readqurantoday.quran.ui.fullSp
import com.readqurantoday.quran.ui.juzOfSurah
import com.readqurantoday.quran.ui.pageNamed

/** ViewHolder for the surah list. */
class SurahRow(v: View, names: Typeface?) : RecyclerView.ViewHolder(v) {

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
        num.text = figures(s.id, res)
        name.text = String(Character.toChars(Mushaf.nameCode(s.id)))
        name.contentDescription = res.getString(R.string.surah_named, s.name)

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
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, v.resources.fullSp(R.dimen.surah_title))
            /* No hinting: same treatment as the page glyphs. */
            t.paint.hinting = Paint.HINTING_OFF
            t.paint.isLinearText = true
        }
        word.text = String(Character.toChars(Mushaf.SURAH_WORD))
        /* One title to a screen reader, not two glyph runs. */
        word.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        roomForLargeText(v)
    }

    // Text keeps the size the phone's font gives it; the row makes room for it instead of cutting it off
    private fun roomForLargeText(v: View) {
        // The number's star grows round a number grown past it
        val disc = (num.textSize * DISC_PER_TEXT).toInt()
        if (disc > num.layoutParams.width) num.layoutParams = num.layoutParams.apply { width = disc; height = disc }

        val nameArea = v.findViewById<LinearLayout>(R.id.name_area)
        // Past this the juz and pages leave no room beside the name, so they go under it and the English name may take two lines
        if (v.resources.configuration.fontScale > STACK_FROM) {
            val meta = v.findViewById<LinearLayout>(R.id.meta)
            (meta.parent as ViewGroup).removeView(meta)
            meta.gravity = Gravity.START
            nameArea.addView(meta, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = english.layoutParams.let { (it as ViewGroup.MarginLayoutParams).topMargin }
            })
            english.maxLines = 2
        }

        // A name still wider than its room puts سورة above it rather than lose its end
        val title = v.findViewById<LinearLayout>(R.id.title)
        nameArea.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val wide = word.paint.measureText(word.text, 0, word.text.length) + name.paint.measureText(name.text, 0, name.text.length) +
                (name.layoutParams as ViewGroup.MarginLayoutParams).marginStart
            val stacked = wide > nameArea.width && nameArea.width > 0
            val want = if (stacked) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            if (title.orientation != want) title.post { title.orientation = want }
        }
    }

    private companion object {
        // The star's size over its number's type size, as the layout sets them, the figure inside its points; and the font scale past which the row stacks
        const val DISC_PER_TEXT = 3.1f
        const val STACK_FROM = 1.1f
    }
}
