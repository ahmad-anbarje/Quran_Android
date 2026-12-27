package com.readqurantoday.quran.ui

import android.util.TypedValue
import android.widget.TextView
import com.readqurantoday.quran.R

/** Writes a row's number in its star, smaller when its digits would reach past the star's edge. */
fun TextView.starNumber(n: Int) {
    val said = figures(n, resources)
    setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.num_disc_text))
    // By the widest digit, so numbers of one length share a size down the list
    val wide = (0..9).maxOf { paint.measureText(figures(it, resources)) } * said.length
    val room = resources.getDimension(R.dimen.num_disc) * STAR_ROOM
    if (wide > room) setTextSize(TypedValue.COMPLEX_UNIT_PX, textSize * room / wide)
    text = said
}

// Of the star's width, what is clear of its notches at the digits' height
private const val STAR_ROOM = 0.68f

/** Grows a row's star with the phone's font setting, so its number stays inside. */
fun TextView.growStar() {
    val disc = (resources.getDimension(R.dimen.num_disc) * resources.configuration.fontScale).toInt()
    if (disc > layoutParams.width) layoutParams = layoutParams.apply { width = disc; height = disc }
}
