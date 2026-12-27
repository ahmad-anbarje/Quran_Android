package com.readqurantoday.quran.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.readqurantoday.quran.R
import com.readqurantoday.quran.offMain
import com.readqurantoday.quran.account.Session
import com.readqurantoday.quran.account.SignIn
import com.readqurantoday.quran.data.Mushaf
import com.readqurantoday.quran.data.loadWordTips
import com.readqurantoday.quran.page.MushafPageView
import com.readqurantoday.quran.reader.showTajweedLegend
import com.readqurantoday.quran.ui.Choice
import com.readqurantoday.quran.ui.IconChoice
import com.readqurantoday.quran.ui.STORE_URL
import com.readqurantoday.quran.ui.actionRow
import com.readqurantoday.quran.ui.card
import com.readqurantoday.quran.ui.iconChoices
import com.readqurantoday.quran.ui.markSegment
import com.readqurantoday.quran.ui.openLink
import com.readqurantoday.quran.ui.shareApp
import com.readqurantoday.quran.ui.sheet
import com.readqurantoday.quran.ui.switchRow
import com.readqurantoday.quran.video.VideoActivity

// Settings screens built as titled cards: general, and reading style with a live page preview
class SettingsPane(private val host: Activity, private val into: LinearLayout) {

    private val blow = host.layoutInflater
    private var preview: MushafPageView? = null

    // A context in the theme being styled, so values and preview colours follow it
    private var look: Context = host

    /** The settings tab: General, ending in the ways through to reading style and downloads. */
    fun general(openStyle: () -> Unit, openDownloads: () -> Unit) {
        into.removeAllViews()

        group(R.string.set_theme) { rows ->
            rows.add(blow.iconChoices(into, THEMES.map { it.second }, THEMES.indexOfFirst { it.first == Settings.theme(host) }) {
                Settings.setTheme(host, THEMES[it].first)
            })
            rows.add(lookSwitch())
        }

        group(R.string.set_group_general) { rows ->
            // Fourteen to read in, and the app's own words follow
            rows.add(linkRow(R.string.set_language, { host.pickLanguage { general(openStyle, openDownloads) } }, value = languageName(host)))
            rows.add(linkRow(R.string.set_group_reading, openStyle,
                dots = listOf(Settings.highlightColor(host), Settings.resolvedAyahColor(host))))
            rows.add(linkRow(R.string.set_downloads, openDownloads))
            rows.add(linkRow(R.string.video_title, { host.startActivity(Intent(host, VideoActivity::class.java)) }))
        }

        group(R.string.quran_id) { rows ->
            rows.add(quranIdRow { general(openStyle, openDownloads) })
        }

        group(R.string.set_group_app) { rows ->
            rows.add(linkRow(R.string.set_share, { host.shareApp() }))
            rows.add(linkRow(R.string.set_rate, { host.openLink(STORE_URL) }))
            rows.add(linkRow(R.string.set_report, { host.startActivity(Intent(host, FeedbackActivity::class.java)) }))
            rows.add(linkRow(R.string.set_about, { host.startActivity(Intent(host, AboutActivity::class.java)) }))
        }
    }

    /** The reading style screen: the preview, what shows on the page, then each colour and weight for who asks. */
    fun readingStyle(night: Boolean = host.isNight) {
        into.removeAllViews()
        look = inTheme(night)

        group(R.string.set_preview) { rows ->
            rows.add(previewLine())
        }

        group(0) { rows ->
            rows.add(blow.switchRow(into, host.getString(R.string.set_word_tip), Settings.translit(host)) {
                Settings.setTranslit(host, it)
                sayTip()
            })
            rows.add(blow.switchRow(into, host.getString(R.string.set_page_frame), Settings.pageFrame(look)) {
                Settings.setPageFrame(look, it)
                preview?.invalidate()
            })
            if (Settings.pageTuning(host)) rows.add(blow.switchRow(into, host.getString(R.string.set_guides), Settings.headGuides(host)) {
                Settings.setHeadGuides(host, it)
            })
            if (Settings.pageTuning(host)) rows.add(blow.switchRow(into, host.getString(R.string.tune_panel), Settings.tunePanel(host)) {
                Settings.setTunePanel(host, it)
            })
        }

        group(0) { rows ->
            rows.add(linkRow(R.string.set_tajweed_legend, { host.showTajweedLegend() },
                dots = listOf(host.getColor(R.color.tajweed_ghunnah), host.getColor(R.color.tajweed_obligatory))))
            rows.add(blow.switchRow(into, host.getString(R.string.set_advanced), Settings.styleAdvanced(host)) {
                Settings.setStyleAdvanced(host, it)
                readingStyle()
            })
        }
        // Each colour and weight by hand is for a reader who asks for them
        if (!Settings.styleAdvanced(host)) return

        // Day and night keep their own colours; everything below edits the one picked here
        group(0) { rows ->
            rows.add(themeSwitch(night))
        }

        // Page and ink first: they decide contrast for everything else
        group(R.string.set_group_page) { rows ->
            rows.add(colorRow(
                label = R.string.set_paper_color,
                current = { Settings.paperColor(look) },
                fallback = { look.getColor(R.color.paper) },
                picks = PAPER_PICKS,
                trial = { line, c -> line.tryOn(paper = c) },
                keep = { Settings.setPaperColor(look, it) },
                reset = { Settings.resetPaperColor(look) }
            ))
            rows.add(colorRow(
                label = R.string.set_ink_color,
                current = { Settings.inkColor(look) },
                fallback = { look.getColor(R.color.ink) },
                picks = INK_PICKS,
                trial = { line, c -> line.tryOn(ink = c) },
                keep = { Settings.setInkColor(look, it) },
                reset = { Settings.resetInkColor(look) }
            ))
            rows.add(choiceRow(
                label = R.string.set_ink_weight,
                options = WEIGHT_NAMES,
                current = { Settings.inkWeight(look) },
                choose = { Settings.setInkWeight(look, it) }
            ))
            rows.add(choiceRow(
                label = R.string.set_label_weight,
                options = WEIGHT_NAMES,
                current = { Settings.labelWeight(look) },
                choose = { Settings.setLabelWeight(look, it) }
            ))
        }

        group(R.string.set_group_word) { rows ->
            rows.add(colorRow(
                label = R.string.set_highlight_color,
                current = { Settings.highlightColor(look) },
                fallback = { look.getColor(R.color.ink_lit) },
                picks = ACCENT_PICKS,
                trial = { line, c -> line.tryOn(lit = c) },
                keep = { Settings.setHighlightColor(look, it) },
                reset = { Settings.resetHighlightColor(look) }
            ))
            rows.add(choiceRow(
                label = R.string.set_lit_weight,
                options = WEIGHT_NAMES,
                current = { Settings.litWeight(look) },
                choose = { Settings.setLitWeight(look, it) }
            ))
        }

        group(R.string.set_group_ayah) { rows ->
            rows.add(colorRow(
                label = R.string.set_ayah_color,
                current = { Settings.resolvedAyahColor(look) },
                fallback = { look.getColor(R.color.ayah_mark) },
                picks = ACCENT_PICKS,
                trial = { line, c -> line.tryOn(mark = c) },
                keep = { Settings.setAyahColor(look, it) },
                reset = { Settings.resetAyahColor(look) }
            ))
            rows.add(choiceRow(
                label = R.string.set_ayah_weight,
                options = WEIGHT_NAMES,
                current = { Settings.ayahWeight(look) },
                choose = { Settings.setAyahWeight(look, it) }
            ))
        }

        // Asks first, naming the theme, since a stray tap would undo a lot of choices
        val themeName = host.getString(if (night) R.string.theme_dark else R.string.theme_light)
        group(0) { rows ->
            rows.add(actionRow(R.string.reset_all) {
                host.sheet(host.getString(R.string.reset_all_ask, themeName),
                    listOf(Choice(host.getString(R.string.reset_all_do)))) {
                    Settings.resetStyle(look)
                    readingStyle(night)
                }
            })
        }
    }

    // Title 0 means a card without a heading
    private fun group(title: Int, fill: (MutableList<View>) -> Unit) {
        val rows = ArrayList<View>()
        fill(rows)
        blow.card(into, title, rows)
    }

    // Signed out, it signs in; signed in, it names the account and offers to sign out
    private fun quranIdRow(rebuild: () -> Unit): View {
        if (!Session.signedIn(host)) return actionRow(R.string.quran_id_sign_in) { SignIn.start(host) }
        return blow.inflate(R.layout.row_setting, into, false).apply {
            findViewById<TextView>(R.id.set_label).setText(R.string.quran_id_account)
            findViewById<TextView>(R.id.set_value).text = Session.name(host) ?: host.getString(R.string.quran_id_connected)
            setOnClickListener {
                host.sheet(host.getString(R.string.quran_id_sign_out_ask), listOf(Choice(host.getString(R.string.quran_id_sign_out)))) {
                    Session.signOut(host)
                    rebuild()
                }
            }
        }
    }

    // Colour dots are read fresh on every build
    private fun linkRow(label: Int, open: () -> Unit, value: String = "", dots: List<Int> = emptyList()): View {
        val row = blow.inflate(R.layout.row_setting_link, into, false)
        row.findViewById<TextView>(R.id.set_label).setText(label)
        if (value.isNotEmpty()) row.findViewById<TextView>(R.id.set_value).apply {
            text = value
            visibility = View.VISIBLE
        }
        // No dots for a screen without colours
        listOf(R.id.set_dot, R.id.set_dot_2).forEachIndexed { i, id ->
            val dot = row.findViewById<ImageView>(id)
            val colour = dots.getOrNull(i)
            if (colour == null) dot.visibility = View.GONE
            else dot.imageTintList = ColorStateList.valueOf(colour)
        }
        row.findViewById<ImageView>(R.id.set_go).imageTintList =
            ColorStateList.valueOf(host.getColor(R.color.text_mute))
        row.setOnClickListener { open() }
        return row
    }

    // Indexes into options; picking re-reads the row and preview
    private fun choiceRow(
        label: Int,
        options: List<Int>,
        current: () -> Int,
        choose: (Int) -> Unit
    ): View {
        val row = blow.inflate(R.layout.row_setting, into, false)
        row.findViewById<TextView>(R.id.set_label).setText(label)
        val shown = row.findViewById<TextView>(R.id.set_value)
        fun say() = shown.setText(options.getOrElse(current()) { options[0] })
        say()
        row.setOnClickListener {
            val now = current()
            host.sheet(
                host.getString(label),
                options.mapIndexed { i, name -> Choice(host.getString(name), on = i == now) }
            ) { picked ->
                choose(picked)
                say()
                preview?.invalidate()
            }
        }
        return row
    }

    // The whole app's look; the screen is made again so all of it takes the new one
    private fun lookSwitch(): View = blow.iconChoices(into, LOOKS.map { it.second }, LOOKS.indexOfFirst { it.first == Settings.look(host) }) {
        val which = LOOKS[it].first
        if (which != Settings.look(host)) {
            Settings.setLook(host, which)
            host.recreate()
        }
    }

    // Picking the other theme rebuilds the screen in it
    private fun themeSwitch(night: Boolean): View {
        val row = blow.inflate(R.layout.row_setting_segment, into, false)
        val day = row.findViewById<TextView>(R.id.seg_first).apply { setText(R.string.theme_light) }
        val dark = row.findViewById<TextView>(R.id.seg_second).apply { setText(R.string.theme_dark) }
        val face = day.typeface
        day.markSegment(!night, face)
        dark.markSegment(night, face)
        day.setOnClickListener { if (night) readingStyle(night = false) }
        dark.setOnClickListener { if (!night) readingStyle(night = true) }
        return row
    }

    // Settings keys and colour resources both follow the configuration's night bit
    private fun inTheme(night: Boolean): Context {
        val conf = Configuration(host.resources.configuration)
        conf.uiMode = (conf.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            (if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        return host.createConfigurationContext(conf)
    }

    // The theme's current colours, offered as-is on the sheet
    private fun inUse() = intArrayOf(
        Settings.paperColor(look),
        Settings.inkColor(look),
        Settings.highlightColor(look),
        Settings.resolvedAyahColor(look)
    )

    /* A row that does one thing when tapped. */
    private fun actionRow(label: Int, act: () -> Unit): View = blow.actionRow(into, label, act)

    /* A label, the colour as it stands, and a reset. The row opens the colour sheet. */
    private fun colorRow(
        label: Int,
        current: () -> Int,
        fallback: () -> Int,
        picks: IntArray,
        trial: (MushafPageView, Int) -> Unit,
        keep: (Int) -> Unit,
        reset: () -> Unit
    ): View {
        val row = blow.inflate(R.layout.row_setting_color, into, false)
        row.findViewById<TextView>(R.id.set_label).setText(label)
        val dot = row.findViewById<ImageView>(R.id.set_dot)

        fun say() {
            dot.imageTintList = ColorStateList.valueOf(current())
            preview?.invalidate()
        }
        say()

        row.setOnClickListener {
            host.colorSheet(host.getString(label), look, current(), fallback(), picks, inUse(), trial) {
                keep(it)
                say()
            }
        }
        row.findViewById<View>(R.id.set_reset).setOnClickListener {
            reset()
            say()
        }
        return row
    }

    // Re-reads the style on its next draw via Settings.styleVersion
    private fun previewLine(): View {
        Mushaf.load(host)
        val line = MushafPageView(look).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                host.resources.getDimensionPixelSize(R.dimen.preview_read)
            )
            previewMode = true
            previewAsRead = true
            tipClosable = false
            show(MushafPageView.PREVIEW_PAGE)
        }
        preview = line
        sayTip()
        return line
    }

    // The preview's word label, its words read first when they are not yet
    private fun sayTip() {
        preview?.invalidate()
        if (Settings.translit(host)) offMain({ loadWordTips(host) }) { preview?.invalidate() }
    }

    private companion object {

        val THEMES = listOf(
            Settings.LIGHT to IconChoice(R.drawable.ic_sun, R.string.theme_light),
            Settings.DARK to IconChoice(R.drawable.ic_moon, R.string.theme_dark),
            Settings.BY_SYSTEM to IconChoice(R.drawable.ic_theme_system, R.string.theme_system)
        )

        val LOOKS = listOf(
            Settings.LOOK_BLUE to IconChoice(R.drawable.ic_look, R.string.look_blue, colour = R.color.look_blue),
            Settings.LOOK_GREEN to IconChoice(R.drawable.ic_look, R.string.look_green, colour = R.color.look_green)
        )

        /* In the order of Settings.WEIGHT_*, lightest first. */
        val WEIGHT_NAMES = listOf(
            R.string.weight_regular, R.string.weight_light, R.string.weight_medium, R.string.weight_bold
        )
    }
}
