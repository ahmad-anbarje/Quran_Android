package com.readqurantoday.quran.ui

import android.app.Activity
import com.readqurantoday.quran.R
import com.readqurantoday.quran.audio.Downloads
import com.readqurantoday.quran.audio.Recite

/** A sheet of the reciters, the one in force marked; [picked] hears the one tapped. */
fun Activity.pickReciter(current: String?, among: List<Recite.Reciter> = Recite.reciters(), picked: (Recite.Reciter) -> Unit) =
    sheet(getString(R.string.reciter), among.map { Choice(it.called(this), about(it), it.id == current) }) { i -> picked(among[i]) }

// What tells two recordings by one reciter apart, then how many surahs are kept on the phone
private fun Activity.about(reciter: Recite.Reciter): String {
    val kept = Downloads.kept(this, reciter.id).size
    return listOfNotNull(
        reciter.note(this).takeIf { it.isNotEmpty() },
        if (kept > 0) "${getString(R.string.dl_kept)}: ${figures(kept, resources)}" else null
    ).joinToString(" · ")
}
