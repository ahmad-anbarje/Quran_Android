package com.readqurantoday.quran.ui

import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.widget.LinearLayout
import android.widget.TextView
import com.readqurantoday.quran.R

/** A sheet that passes the app on: a code to scan from this screen, and its Play link to send. */
fun Activity.shareApp() {
    val dialog = Dialog(this, R.style.SheetDialog)
    val view = layoutInflater.inflate(R.layout.part_sheet, null)
    view.findViewById<TextView>(R.id.sheet_title).setText(R.string.set_share)
    val rows = view.findViewById<LinearLayout>(R.id.sheet_rows)
    rows.addView(layoutInflater.inflate(R.layout.part_share, rows, false).apply {
        findViewById<TextView>(R.id.primary_button).apply {
            setText(R.string.share_send)
            setOnClickListener { dialog.dismiss(); sendLink() }
        }
    })
    raise(dialog, view)
}

private fun Activity.sendLink() {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, getString(R.string.app_name) + "\n" + STORE_URL)
    startActivity(Intent.createChooser(send, getString(R.string.set_share)))
}
