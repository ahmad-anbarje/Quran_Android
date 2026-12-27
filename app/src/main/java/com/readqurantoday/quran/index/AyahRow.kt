package com.readqurantoday.quran.index

import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.TextView
import com.readqurantoday.quran.R
import com.readqurantoday.quran.data.Search
import com.readqurantoday.quran.data.Surahs
import com.readqurantoday.quran.data.pointedMatch
import com.readqurantoday.quran.ui.called
import com.readqurantoday.quran.ui.figures

/** An ayah found by search in [row] (item_search_ayah): its text with the match marked, then where it is. */
fun fillAyahRow(row: View, hit: Search.Hit.Verse) {
    val ctx = row.context
    val a = hit.ayah

    // The matched words are coloured so the eye finds them at once
    val text = SpannableString(a.pointed)
    a.pointedMatch(hit.at, hit.len)?.let {
        text.setSpan(ForegroundColorSpan(ctx.getColor(R.color.accent)), it.first, it.last + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    row.findViewById<TextView>(R.id.ayah_text).text = text

    val name = Surahs.of(a.surah)?.called(ctx.resources).orEmpty()
    row.findViewById<TextView>(R.id.ayah_ref).text =
        ctx.getString(R.string.search_ayah_ref, name, figures(a.ayah, ctx.resources))
}
