package com.readqurantoday.quran.settings

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.readqurantoday.quran.R

/** Fills [grid] with the languages, two to a row, [chosen] lit; rows are [rowHeight] tall, or share the grid's height at 0. */
internal fun Activity.languageTiles(grid: LinearLayout, chosen: String, rowHeight: Int, pick: (String) -> Unit) {
    val tiles = ArrayList<View>()
    fun mark(tag: String) = tiles.forEach { it.isSelected = it.tag == tag }
    for (pair in LANGUAGES.chunked(2)) {
        val row = LinearLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, rowHeight, if (rowHeight == 0) 1f else 0f)
        }
        for (language in pair) {
            val tile = layoutInflater.inflate(R.layout.item_language_tile, row, false)
            tile.findViewById<TextView>(R.id.tile_name).text = language.native
            tile.findViewById<TextView>(R.id.tile_note).apply {
                if (language.english == language.native) visibility = View.GONE else text = language.english
            }
            tile.tag = language.tag
            tile.setOnClickListener {
                mark(language.tag)
                pick(language.tag)
            }
            row.addView(tile)
            tiles.add(tile)
        }
        grid.addView(row)
    }
    mark(chosen)
}
