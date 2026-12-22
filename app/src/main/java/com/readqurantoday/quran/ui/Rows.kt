package com.readqurantoday.quran.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import com.readqurantoday.quran.R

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

/** A row naming a choice and its value (row_progress), that opens the way to change it. */
fun LayoutInflater.pickRow(parent: ViewGroup, label: Int, value: String, pick: () -> Unit): View =
    inflate(R.layout.row_progress, parent, false).apply {
        findViewById<TextView>(R.id.prog_label).setText(label)
        findViewById<TextView>(R.id.prog_value).text = value
        opens(pick)
    }

/** A row that does something when tapped, set as a button (row_setting_action). */
fun LayoutInflater.actionRow(parent: ViewGroup, label: Int, act: () -> Unit): TextView =
    (inflate(R.layout.row_setting_action, parent, false) as TextView).apply {
        setText(label)
        setOnClickListener { act() }
    }

/** One of a few side by side: its icon and its name; an icon that stands for a [colour] keeps it, chosen or not. */
class IconChoice(val icon: Int, val name: Int, val colour: Int? = null)

/** Choices side by side, each an icon over its name, the one at [now] lit; [pick] hears the one tapped. */
fun LayoutInflater.iconChoices(parent: ViewGroup, choices: List<IconChoice>, now: Int, pick: (Int) -> Unit): View {
    val row = inflate(R.layout.row_icon_choices, parent, false) as ViewGroup
    val cells = choices.map { inflate(R.layout.part_icon_choice, row, false) }
    fun mark(on: Int) = cells.forEachIndexed { i, cell -> cell.markIconChoice(i == on, choices[i].colour) }
    cells.forEachIndexed { i, cell ->
        cell.findViewById<ImageView>(R.id.choice_icon).setImageResource(choices[i].icon)
        cell.findViewById<TextView>(R.id.choice_name).setText(choices[i].name)
        cell.setOnClickListener { mark(i); pick(i) }
        row.addView(cell)
    }
    mark(now)
    return row
}

private fun View.markIconChoice(on: Boolean, colour: Int?) {
    isSelected = on
    setBackgroundResource(if (on) R.drawable.seg_on else R.drawable.row_flat)
    findViewById<ImageView>(R.id.choice_icon).imageTintList =
        ColorStateList.valueOf(context.getColor(colour ?: if (on) R.color.accent else R.color.text_mute))
    findViewById<TextView>(R.id.choice_name).setTextColor(context.getColor(if (on) R.color.text else R.color.text_mute))
}

/** A row with a real switch: slide it or tap anywhere on the row; [changed] hears where it ends up. */
fun LayoutInflater.switchRow(parent: ViewGroup, label: String, on: Boolean, changed: (Boolean) -> Unit): View =
    inflate(R.layout.row_switch, parent, false).apply {
        findViewById<TextView>(R.id.switch_label).text = label
        val switch = findViewById<SwitchCompat>(R.id.switch_on)
        // Rows share their ids, so a remade screen would restore one switch's state onto another
        switch.isSaveEnabled = false
        switch.isChecked = on
        switch.contentDescription = label
        switch.setOnCheckedChangeListener { _, now -> changed(now) }
        setOnClickListener { switch.toggle() }
    }
