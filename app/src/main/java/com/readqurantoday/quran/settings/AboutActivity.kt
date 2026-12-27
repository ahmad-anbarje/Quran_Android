package com.readqurantoday.quran.settings

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.readqurantoday.quran.R
import com.readqurantoday.quran.ui.CardsActivity
import com.readqurantoday.quran.ui.DOCKER_URL
import com.readqurantoday.quran.ui.FACEBOOK_URL
import com.readqurantoday.quran.ui.INSTAGRAM_URL
import com.readqurantoday.quran.ui.PRIVACY_URL
import com.readqurantoday.quran.ui.SITE_URL
import com.readqurantoday.quran.ui.SOURCE_URL
import com.readqurantoday.quran.ui.TELEGRAM_URL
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
        layoutInflater.card(into, R.string.about_links, listOf(
            brands(into),
            link(into, R.drawable.ic_globe, R.string.set_website, SITE_URL)
        ))
        layoutInflater.card(into, R.string.about_privacy, listOf(
            note(into, R.string.stats_private),
            link(into, R.drawable.ic_shield, R.string.set_privacy, PRIVACY_URL)
        ))
        layoutInflater.card(into, R.string.about_source, listOf(
            link(into, R.drawable.ic_code, R.string.github, SOURCE_URL),
            link(into, R.drawable.ic_docker, R.string.about_docker, DOCKER_URL)
        ))
        layoutInflater.card(into, R.string.set_credits, listOf(note(into, R.string.credits_text)))
        sayBars()
    }

    private fun note(into: LinearLayout, text: Int): View =
        (layoutInflater.inflate(R.layout.row_setting_note, into, false) as TextView).also { it.setText(text) }

    private fun brands(into: LinearLayout): View {
        val row = layoutInflater.inflate(R.layout.row_brands, into, false) as LinearLayout
        BRANDS.forEach { brand ->
            val cell = layoutInflater.inflate(R.layout.part_brand, row, false)
            cell.findViewById<ImageView>(R.id.brand_icon).setImageResource(brand.icon)
            cell.findViewById<TextView>(R.id.brand_name).setText(brand.name)
            cell.setOnClickListener { openLink(brand.url) }
            row.addView(cell)
        }
        return row
    }

    private fun link(into: LinearLayout, icon: Int, label: Int, url: String): View =
        layoutInflater.inflate(R.layout.row_link, into, false).also {
            val quiet = ColorStateList.valueOf(getColor(R.color.text_mute))
            it.findViewById<ImageView>(R.id.link_icon).apply { setImageResource(icon); imageTintList = quiet }
            it.findViewById<ImageView>(R.id.link_go).imageTintList = quiet
            it.findViewById<TextView>(R.id.link_label).setText(label)
            it.setOnClickListener { openLink(url) }
        }

    private class Brand(val icon: Int, val name: Int, val url: String)

    private companion object {
        val BRANDS = listOf(
            Brand(R.drawable.brand_instagram, R.string.instagram, INSTAGRAM_URL),
            Brand(R.drawable.brand_facebook, R.string.facebook, FACEBOOK_URL),
            Brand(R.drawable.brand_threads, R.string.threads, THREADS_URL),
            Brand(R.drawable.brand_tiktok, R.string.tiktok, TIKTOK_URL),
            Brand(R.drawable.brand_telegram, R.string.telegram, TELEGRAM_URL)
        )
    }
}
