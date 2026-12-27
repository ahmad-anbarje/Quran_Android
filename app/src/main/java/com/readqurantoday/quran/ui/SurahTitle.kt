package com.readqurantoday.quran.ui

import android.content.res.Resources
import android.graphics.Paint
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import androidx.annotation.DimenRes
import com.readqurantoday.quran.R
import com.readqurantoday.quran.data.Mushaf
import com.readqurantoday.quran.data.Surahs

/** Fill a part_surah_title with [surah]'s title at [sizeSp], drawn from the names font like the surah list. */
fun fillSurahTitle(title: View, surah: Int, @DimenRes size: Int) {
    val word = title.findViewById<TextView>(R.id.surah_word)
    val name = title.findViewById<TextView>(R.id.surah_name)
    val face = Mushaf.nameTypeface(title.context)
    for (t in listOf(word, name)) {
        t.typeface = face
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, title.resources.fullSp(size))
        // No hinting: same treatment as the page glyphs
        t.paint.hinting = Paint.HINTING_OFF
        t.paint.isLinearText = true
    }
    word.text = String(Character.toChars(Mushaf.SURAH_WORD))
    name.text = String(Character.toChars(Mushaf.nameCode(surah)))
    word.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    Surahs.of(surah)?.let {
        name.contentDescription = title.resources.run { getString(R.string.surah_named, it.called(this)) }
    }
}

/**
 * A size in sp grown by the phone's whole font setting. Android grows large text less than small text, so a surah's
 * calligraphy, the largest text in its row, would barely grow beside the rest; this grows it alike.
 */
fun Resources.fullSp(@DimenRes size: Int): Float {
    val value = TypedValue()
    getValue(size, value, true)
    if (value.type != TypedValue.TYPE_DIMENSION || value.data and TypedValue.COMPLEX_UNIT_MASK != TypedValue.COMPLEX_UNIT_SP) return getDimension(size)
    return TypedValue.complexToFloat(value.data) * displayMetrics.density * configuration.fontScale
}
