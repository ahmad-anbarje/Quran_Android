package com.readqurantoday.quran.settings

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.readqurantoday.quran.R
import com.readqurantoday.quran.ui.CardsActivity
import com.readqurantoday.quran.ui.DOCKER_URL
import com.readqurantoday.quran.ui.FACEBOOK_URL
import com.readqurantoday.quran.ui.INSTAGRAM_URL
import com.readqurantoday.quran.ui.SITE_URL
import com.readqurantoday.quran.ui.SOURCE_URL
import com.readqurantoday.quran.ui.THREADS_URL
import com.readqurantoday.quran.ui.TIKTOK_URL
import com.readqurantoday.quran.ui.card
import com.readqurantoday.quran.ui.openLink

/** What the app is, how it keeps your statistics private, where developers find its code, and whose work it is built on. */
class AboutActivity : CardsActivity(R.string.set_about) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val into = cards
        val intro = layoutInflater.inflate(R.layout.part_about_intro, into, false)
        intro.findViewById<TextView>(R.id.about_version).text = getString(R.string.about_version, appVersion(this))
        layoutInflater.card(into, 0, listOf(intro))
        layoutInflater.card(into, R.string.about_privacy, listOf(note(into, R.string.stats_private)))
        layoutInflater.card(into, R.string.about_links, listOf(
            link(into, R.string.set_website, R.string.site_host, SITE_URL),
            link(into, R.string.instagram, R.string.instagram_host, INSTAGRAM_URL),
            link(into, R.string.facebook, R.string.facebook_host, FACEBOOK_URL),
            link(into, R.string.threads, R.string.threads_host, THREADS_URL),
            link(into, R.string.tiktok, R.string.tiktok_host, TIKTOK_URL),
            link(into, R.string.about_source, R.string.source_host, SOURCE_URL),
            link(into, R.string.about_docker, R.string.docker_host, DOCKER_URL)
        ))
        layoutInflater.card(into, R.string.set_credits, listOf(note(into, R.string.credits_text)))
        sayBars()
    }

    private fun note(into: LinearLayout, text: Int): View =
        (layoutInflater.inflate(R.layout.row_setting_note, into, false) as TextView).also { it.setText(text) }

    // The address is the value, so the row reads as where it goes
    private fun link(into: LinearLayout, label: Int, shown: Int, url: String): View =
        layoutInflater.inflate(R.layout.row_setting, into, false).also {
            it.findViewById<TextView>(R.id.set_label).setText(label)
            it.findViewById<TextView>(R.id.set_value).setText(shown)
            it.setOnClickListener { openLink(url) }
        }
}
