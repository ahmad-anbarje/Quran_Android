package com.readqurantoday.quran.index

import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import com.readqurantoday.quran.R

/** A list row's play button, its views found once; the colours live in part_row_actions. */
class PlayButton(row: View) {

    private val icon: ImageView = row.findViewById(R.id.play)
    private val wait: ProgressBar = row.findViewById(R.id.play_wait)
    private val label: TextView = row.findViewById(R.id.play_label)

    /** Say what the button is doing. */
    fun say(playing: Boolean, waiting: Boolean) {
        icon.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        // Hidden rather than gone while waiting, so the spinner lands on the disc it replaces
        icon.imageAlpha = if (waiting) 0 else 255
        wait.visibility = if (waiting) View.VISIBLE else View.GONE
        label.setText(if (playing) R.string.stop else R.string.play)
    }
}
