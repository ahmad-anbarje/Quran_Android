package com.readqurantoday.quran.settings

import android.os.Bundle
import com.readqurantoday.quran.R
import com.readqurantoday.quran.ui.CardsActivity

/** How a page looks: the preview line, and the colour and weight of what can be styled. */
class ReadingStyleActivity : CardsActivity(R.string.set_group_reading) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SettingsPane(this, cards).readingStyle()
        sayBars()
    }
}
