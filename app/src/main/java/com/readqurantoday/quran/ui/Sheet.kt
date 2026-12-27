package com.readqurantoday.quran.ui

import android.app.Activity
import android.app.Dialog
import android.graphics.Typeface
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.readqurantoday.quran.R

/** One line in a sheet: what it says, an optional second line, and whether it is the current pick. */
data class Choice(val label: String, val note: String = "", val on: Boolean = false)

// Choices on a bottom sheet, within reach of the thumb
fun Activity.sheet(title: String, choices: List<Choice>, pick: (Int) -> Unit) {
    val dialog = Dialog(this, R.style.SheetDialog)
    val view = layoutInflater.inflate(R.layout.part_sheet, null)
    view.findViewById<TextView>(R.id.sheet_title).text = title

    val rows = view.findViewById<LinearLayout>(R.id.sheet_rows)
    choices.forEachIndexed { i, choice ->
        val row = layoutInflater.inflate(R.layout.item_sheet_row, rows, false)
        row.findViewById<TextView>(R.id.sheet_label).text = choice.label

        val note = row.findViewById<TextView>(R.id.sheet_note)
        if (choice.note.isEmpty()) note.visibility = View.GONE else note.text = choice.note

        markSheetChoice(row, choice.on)
        row.setOnClickListener { dialog.dismiss(); pick(i) }
        rows.addView(row)
    }

    raise(dialog, view)
}

/** Shows an item_sheet_row as the choice in force, or not: its tick, the soft pill behind it, its name in bold. */
fun markSheetChoice(row: View, on: Boolean) {
    row.isSelected = on
    // Invisible rather than gone: the labels stay on one column down the sheet
    row.findViewById<View>(R.id.sheet_tick).visibility = if (on) View.VISIBLE else View.INVISIBLE
    // From the plain face each time: a reused row would otherwise keep its bold
    row.findViewById<TextView>(R.id.sheet_label).apply {
        setTypeface(Typeface.create(typeface, Typeface.NORMAL), if (on) Typeface.BOLD else Typeface.NORMAL)
    }
}

/** A sheet that asks for a whole number in [range], prefilled with [current]; [keep] is the action's label. */
fun Activity.askNumber(title: String, keep: String, current: Int, range: IntRange, done: (Int) -> Unit) {
    val dialog = Dialog(this, R.style.SheetDialog)
    val view = layoutInflater.inflate(R.layout.part_sheet, null)
    view.findViewById<TextView>(R.id.sheet_title).text = title
    val rows = view.findViewById<LinearLayout>(R.id.sheet_rows)
    val part = layoutInflater.inflate(R.layout.part_sheet_number, rows, false)
    rows.addView(part)

    val box = part.findViewById<android.widget.EditText>(R.id.sheet_number)
    val clear = part.findViewById<View>(R.id.sheet_clear)
    (clear as android.widget.ImageView).imageTintList =
        android.content.res.ColorStateList.valueOf(getColor(R.color.text_mute))
    clear.setOnClickListener { box.text.clear() }
    box.doAfterTextChanged { clear.visibility = if (it.isNullOrEmpty()) View.GONE else View.VISIBLE }
    box.setText(figures(current, resources))
    box.setSelection(box.text.length)
    val save = {
        // Past either end is brought to that end; only an empty box keeps the sheet open
        val n = latinDigits(box.text.toString()).toIntOrNull()
        if (n != null) { dialog.dismiss(); done(n.coerceIn(range)) }
    }
    part.findViewById<TextView>(R.id.sheet_keep).apply {
        text = keep
        setOnClickListener { save() }
    }
    box.setOnEditorActionListener { _, _, _ -> save(); true }

    // Asked before the sheet shows, or the keyboard may not come up with it
    box.requestFocus()
    dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
    raise(dialog, view)
}

/** A sheet with nothing to choose — it only has something to say. */
fun Activity.notice(said: String) {
    val dialog = Dialog(this, R.style.SheetDialog)
    val view = layoutInflater.inflate(R.layout.part_sheet, null)
    view.findViewById<TextView>(R.id.sheet_title).text = said
    view.setOnClickListener { dialog.dismiss() }
    raise(dialog, view)
}

// The sheet reaches the screen's edge, but what is on it stops above the navigation bar, and above the keyboard
private fun clearFoot(view: View) {
    val foot = maxOf(view.paddingBottom, view.resources.getDimensionPixelSize(R.dimen.sheet_foot))
    view.updatePadding(bottom = foot)
    ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
        view.updatePadding(bottom = foot + insets.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime()).bottom)
        insets
    }
}

// Leaves the host's system bars as they are, so a sheet does not bring back hidden bars
internal fun Activity.raise(dialog: Dialog, view: View) {
    clearFoot(view)
    // Slid down by its grip as well as closed by a tap outside
    dialog.setContentView(SheetDrag(this) { dialog.dismiss() }.apply { addView(view) })

    // Asked of the status bar alone: systemBars() also counts a caption bar, which phones never show
    val bare = ViewCompat.getRootWindowInsets(window.decorView)
        ?.isVisible(WindowInsetsCompat.Type.statusBars()) == false

    dialog.window?.let { pane ->
        pane.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        pane.setGravity(Gravity.BOTTOM)
        // Before Android 11 only the window resizing makes room for the keyboard
        if (bare || Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) WindowCompat.setDecorFitsSystemWindows(pane, false)
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) pane.setSoftInputMode(pane.attributes.softInputMode or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        // The bar's buttons stay readable on a light sheet and a dark one
        WindowInsetsControllerCompat(pane, pane.decorView).isAppearanceLightNavigationBars =
            WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightNavigationBars
    }

    dialog.show()

    /* Only takes once the sheet's window is up. */
    if (bare) dialog.window?.let { pane ->
        WindowInsetsControllerCompat(pane, pane.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}
