package com.readqurantoday.quran

import android.content.res.ColorStateList
import android.content.res.Resources
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.widget.TextViewCompat

// A list row's shapes are fixed (its number disc, its buttons, its meta column), so its text grows with the phone's font only so far
private const val ROW_TEXT_MOST = 1.3f

/** A text size [px], as the phone's font setting has grown it, held to what a list row can take. */
fun Resources.rowText(px: Float): Float =
    configuration.fontScale.let { if (it > ROW_TEXT_MOST) px * ROW_TEXT_MOST / it else px }

/** Holds every text in this row to [rowText], so the phone's largest font sizes do not break it; self-sizing labels fit themselves. */
fun View.holdRowText() {
    if (this is TextView && TextViewCompat.getAutoSizeTextType(this) == TextViewCompat.AUTO_SIZE_TEXT_TYPE_NONE) {
        setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.rowText(textSize))
    }
    if (this is ViewGroup) for (i in 0 until childCount) getChildAt(i).holdRowText()
}

/** A statistics row (row_progress) that opens or changes something: an arrow in the accent after its value. */
fun View.opens(act: () -> Unit) {
    findViewById<ImageView>(R.id.prog_go).apply {
        setImageResource(R.drawable.ic_chevron)
        imageTintList = ColorStateList.valueOf(context.getColor(R.color.accent))
        visibility = View.VISIBLE
    }
    isClickable = true
    setOnClickListener { act() }
}

/** A row with a real switch: slide it or tap anywhere on the row; [changed] hears where it ends up. */
fun LayoutInflater.switchRow(parent: ViewGroup, label: String, on: Boolean, changed: (Boolean) -> Unit): View =
    inflate(R.layout.row_switch, parent, false).apply {
        findViewById<TextView>(R.id.switch_label).text = label
        val switch = findViewById<SwitchCompat>(R.id.switch_on)
        switch.isChecked = on
        switch.contentDescription = label
        switch.setOnCheckedChangeListener { _, now -> changed(now) }
        setOnClickListener { switch.toggle() }
    }
