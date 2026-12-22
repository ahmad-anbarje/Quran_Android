package com.readqurantoday.quran.settings

import android.app.Activity
import android.app.Dialog
import android.view.ViewGroup
import android.widget.TextView
import com.readqurantoday.quran.R

/** The first start's question, asked once: Arabic stands chosen, so going back keeps it too. */
fun Activity.welcomeLanguage(done: () -> Unit) {
    val dialog = Dialog(this, R.style.WelcomeDialog)
    val view = layoutInflater.inflate(R.layout.part_language_welcome, null)
    var chosen = "ar"

    // The rows share the screen's height, so all fourteen fit without scrolling
    languageTiles(view.findViewById(R.id.welcome_tiles), chosen, rowHeight = 0) { chosen = it }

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
