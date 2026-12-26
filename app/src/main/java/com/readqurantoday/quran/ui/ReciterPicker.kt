package com.readqurantoday.quran.ui

import android.app.Activity
import android.app.Dialog
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.readqurantoday.quran.R
import com.readqurantoday.quran.audio.Downloads
import com.readqurantoday.quran.audio.Recite
import com.readqurantoday.quran.audio.ReciterSample
import com.readqurantoday.quran.audio.warnIfMuted

/** A sheet of the reciters, each heard before being chosen; [picked] hears the one tapped. */
fun Activity.pickReciter(current: String?, among: List<Recite.Reciter> = Recite.reciters(), picked: (Recite.Reciter) -> Unit) {
    val dialog = Dialog(this, R.style.SheetDialog)
    val view = layoutInflater.inflate(R.layout.part_sheet, null)
    view.findViewById<TextView>(R.id.sheet_title).setText(R.string.reciter)
    val into = view.findViewById<LinearLayout>(R.id.sheet_rows)
    val rows = among.associate { it.id to layoutInflater.inflate(R.layout.item_reciter, into, false) }

    lateinit var sample: ReciterSample
    fun repaint() = rows.forEach { (id, row) ->
        val on = sample.playing == id
        row.findViewById<ImageView>(R.id.sample_icon).apply {
            setImageResource(if (on) R.drawable.ic_pause else R.drawable.ic_play)
            visibility = if (on && sample.loading) View.INVISIBLE else View.VISIBLE
        }
        row.findViewById<View>(R.id.sample_wait).visibility = if (on && sample.loading) View.VISIBLE else View.GONE
    }
    sample = ReciterSample(this, changed = ::repaint, failed = { notice(getString(R.string.recite_unheard)) })

    among.forEach { reciter ->
        val row = rows.getValue(reciter.id)
        val name = reciter.called(this)
        row.findViewById<TextView>(R.id.sheet_label).text = name
        row.findViewById<TextView>(R.id.sheet_note).apply {
            text = about(reciter)
            visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
        }
        markSheetChoice(row, reciter.id == current)
        row.findViewById<View>(R.id.sample).apply {
            contentDescription = getString(R.string.reciter_sample, name)
            setOnClickListener {
                sample.toggle(reciter.id)
                if (sample.playing != null) warnIfMuted()
            }
        }
        row.setOnClickListener {
            // Before the choice is heard, so it finds the recitation as it was
            sample.end()
            dialog.dismiss()
            picked(reciter)
        }
        into.addView(row)
    }
    dialog.setOnDismissListener { sample.end() }
    raise(dialog, view)
}

// What tells two recordings by one reciter apart, then how many surahs are kept on the phone
private fun Activity.about(reciter: Recite.Reciter): String {
    val kept = Downloads.kept(this, reciter.id).size
    return listOfNotNull(
        reciter.note(this).takeIf { it.isNotEmpty() },
        if (kept > 0) "${getString(R.string.dl_kept)}: ${figures(kept, resources)}" else null
    ).joinToString(" · ")
}
