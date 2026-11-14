package com.readqurantoday.quran.settings

import android.os.Bundle
import com.readqurantoday.quran.R
import com.readqurantoday.quran.audio.Recite
import com.readqurantoday.quran.audio.SavePermission
import com.readqurantoday.quran.data.Surahs
import com.readqurantoday.quran.ui.CardsActivity

/** Downloads: per reciter, what is kept for offline listening, and copies saved to the phone. */
class DownloadsActivity : CardsActivity(R.string.set_downloads) {

    private val mayKeep = SavePermission(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Surahs.load(this)
        Recite.load(this)

        DownloadsPane(this, cards, mayKeep::then).build()
        sayBars()
    }
}
