package com.readqurantoday.quran

import android.graphics.Paint
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.DimenRes
import kotlin.math.abs

/** Fill a part_surah_title with [surah]'s title at [sizeSp], drawn from the names font like the surah list. */
fun fillSurahTitle(title: View, surah: Int, @DimenRes size: Int) {
    val word = title.findViewById<TextView>(R.id.surah_word)
    val name = title.findViewById<TextView>(R.id.surah_name)
    val face = Mushaf.nameTypeface(title.context)
    for (t in listOf(word, name)) {
        t.typeface = face
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, title.resources.rowText(title.resources.getDimension(size)))
        // No hinting: same treatment as the page glyphs
        t.paint.hinting = Paint.HINTING_OFF
        t.paint.isLinearText = true
    }
    word.text = String(Character.toChars(Mushaf.SURAH_WORD))
    name.text = String(Character.toChars(Mushaf.nameCode(surah)))
    word.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    Surahs.of(surah)?.let {
        name.contentDescription = title.resources.getString(R.string.surah_named, it.name)
    }
}

/**
 * Keeps a surah title's glyphs, [word] then [name], within [area]'s width: at [size] where they fit, smaller where a
 * large font leaves the row less room, so the name is never cut off.
 */
fun keepTitleWithin(area: View, word: TextView, name: TextView, @DimenRes size: Int) {
    area.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
        val room = area.width - area.paddingLeft - area.paddingRight
        if (room <= 0 || word.textSize <= 0f) return@addOnLayoutChangeListener
        val full = area.resources.rowText(area.resources.getDimension(size))
        val gap = (name.layoutParams as? ViewGroup.MarginLayoutParams)?.marginStart ?: 0
        val wide = (word.paint.measureText(word.text, 0, word.text.length) +
            name.paint.measureText(name.text, 0, name.text.length)) * full / word.textSize + gap
        val want = if (wide > room) full * room / wide else full
        // Set after this layout, which then runs again at the size that fits
        if (abs(want - word.textSize) > 0.5f) area.post { for (t in listOf(word, name)) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, want) }
    }
}
