package com.readqurantoday.quran.reader

import android.app.Activity
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.readqurantoday.quran.R
import com.readqurantoday.quran.page.PageTint
import com.readqurantoday.quran.page.bandGround
import com.readqurantoday.quran.page.PageLine
import com.readqurantoday.quran.page.PageTune
import com.readqurantoday.quran.settings.Settings
import com.readqurantoday.quran.settings.colorSheet
import com.readqurantoday.quran.ui.actionRow
import com.readqurantoday.quran.ui.stepperRow
import com.readqurantoday.quran.ui.switchRow

/**
 * Test builds only: the page measures' steppers over the middle of the reader, so each change shows on the page at once.
 * Called on every return to the reader, so the switch in the settings shows or hides it without a restart.
 */
fun Activity.tunePanel(root: FrameLayout, redraw: () -> Unit) {
    val shown = root.findViewWithTag<View>(PANEL_TAG)
    if (!Settings.tunePanel(this)) {
        root.removeView(shown)
        return
    }
    if (shown != null) return
    Settings.dropStaleTune(this)
    val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    val panel = ScrollView(this).apply {
        tag = PANEL_TAG
        setBackgroundColor(getColor(R.color.surface))
        elevation = resources.getDimension(R.dimen.elevation_player)
        addView(list)
    }
    fun fill() {
        list.removeAllViews()
        for (t in PageTune.entries) list.addView(stepperRow(list, t.label, Settings.tune(this, t.name, t.default), t.range, t.step) {
            Settings.setTune(this, t.name, it)
            redraw()
            // Once the page has drawn, the moves' limits are known again
            list.postDelayed(::fill, REACH_WAIT)
        })
        for (night in listOf(false, true)) for (t in PageTint.entries) list.addView(tintRow(list, t, night, redraw, ::fill))
        for (l in PageLine.entries) list.addView(layoutInflater.switchRow(list, getString(l.label), l.on(this)) {
            Settings.setTuneOn(this, l.name, it)
            redraw()
        })
        list.addView(layoutInflater.actionRow(list, R.string.tune_reset) {
            Settings.resetTune(this, PageTune.entries.map { it.name } + PageLine.entries.map { it.name } +
                PageTint.entries.flatMap { listOf(it.key(false), it.key(true)) })
            redraw()
            fill()
        })
        list.addView(layoutInflater.actionRow(list, R.string.tune_close) {
            Settings.setTunePanel(this, false)
            root.removeView(panel)
        })
    }
    fill()
    // Over the text's middle, so the head and the foot stay in sight
    root.addView(panel, FrameLayout.LayoutParams(MATCH_PARENT, (resources.displayMetrics.heightPixels * SHARE).toInt(), Gravity.CENTER))
}

// A border colour's row for day or [night]: its label and colour as it stands; a tap opens the colour sheet, trying each colour on the page
private fun Activity.tintRow(parent: LinearLayout, tint: PageTint, night: Boolean, redraw: () -> Unit, refill: () -> Unit): View =
    layoutInflater.inflate(R.layout.row_setting_color, parent, false).apply {
        val label = if (night) tint.nightLabel else tint.dayLabel
        val before = tint.colour(this@tintRow, night)
        val shown = before ?: themeColour(tint, night)
        findViewById<TextView>(R.id.set_label).setText(label)
        findViewById<ImageView>(R.id.set_dot).imageTintList = ColorStateList.valueOf(shown)
        setOnClickListener {
            colorSheet(getString(label), this@tintRow, shown, themeColour(tint, night), TINT_PICKS, intArrayOf(),
                trial = { preview, c -> tint.set(this@tintRow, night, c); preview.invalidate(); redraw() },
                dropped = { tint.set(this@tintRow, night, before); redraw() }) {
                tint.set(this@tintRow, night, it)
                redraw()
                refill()
            }
        }
        findViewById<View>(R.id.set_reset).setOnClickListener {
            tint.set(this@tintRow, night, null)
            redraw()
            refill()
        }
    }

// The theme's own colour for [tint], as the page draws it unset; by this screen's colours, so only a guide for the other mode
private fun Activity.themeColour(tint: PageTint, night: Boolean): Int {
    val paper = Settings.paperColor(this)
    val frame = tint.takeIf { it != PageTint.FRAME }?.let { PageTint.FRAME.colour(this, night) }
        ?: if (night) getColor(R.color.frame_night) else Settings.resolvedAyahColor(this)
    return when (tint) {
        PageTint.FRAME -> frame
        PageTint.BAND -> if (night) paper else bandGround(frame, paper)
        PageTint.ALMOND -> if (night) paper else getColor(R.color.almond_day)
        PageTint.CARTOUCHE -> paper
        PageTint.LABEL -> Settings.inkColor(this)
    }
}

// Quick picks: the medallion's blues and navies
private val TINT_PICKS = intArrayOf(
    0xFF155982.toInt(), 0xFF5AAEDD.toInt(), 0xFF1A3157.toInt(), 0xFF2B4C7E.toInt(),
    0xFF46699B.toInt(), 0xFF6F7479.toInt(), 0xFF1C2E3D.toInt()
)

private const val SHARE = 0.4f
private const val PANEL_TAG = "tune-panel"
private const val REACH_WAIT = 150L
