package com.readqurantoday.quran.settings

import android.app.Activity
import android.app.Dialog
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.readqurantoday.quran.R

/** The first start's question, asked once: Arabic stands chosen, so going back keeps it too. */
fun Activity.welcomeLanguage(done: () -> Unit) {
    val dialog = Dialog(this, R.style.WelcomeDialog)
    val view = layoutInflater.inflate(R.layout.part_language_welcome, null)
    var chosen = "ar"

    val grid = view.findViewById<LinearLayout>(R.id.welcome_tiles)
    val tiles = ArrayList<View>()
    for (pair in LANGUAGES.chunked(2)) {
        // The rows share the screen's height, so all fourteen fit without scrolling
        val row = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        for (language in pair) {
            val tile = layoutInflater.inflate(R.layout.item_language_tile, row, false)
            tile.findViewById<TextView>(R.id.tile_name).text = language.native
            tile.findViewById<TextView>(R.id.tile_note).apply {
                if (language.english == language.native) visibility = View.GONE else text = language.english
            }
            tile.tag = language.tag
            tile.isSelected = language.tag == chosen
            tile.setOnClickListener {
                chosen = language.tag
                tiles.forEach { it.isSelected = it.tag == chosen }
            }
            row.addView(tile)
            tiles.add(tile)
        }
        grid.addView(row)
    }

    // Kept however the screen is left, so it is never asked a second time
    var kept = false
    val keep = {
        if (!kept) {
            kept = true
            readIn(chosen)
            done()
        }
    }
    view.findViewById<TextView>(R.id.primary_button).apply {
        setText(R.string.language_continue)
        setOnClickListener { dialog.dismiss() }
    }
    dialog.setOnDismissListener { keep() }

    dialog.setContentView(view)
    dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    dialog.show()
}
