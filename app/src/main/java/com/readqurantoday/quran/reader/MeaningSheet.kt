package com.readqurantoday.quran.reader

import android.app.Activity
import android.app.Dialog
import android.content.res.ColorStateList
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.UnderlineSpan
import android.view.View
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import com.readqurantoday.quran.R
import com.readqurantoday.quran.data.Ayat
import com.readqurantoday.quran.data.EndPages
import com.readqurantoday.quran.data.Meanings
import com.readqurantoday.quran.data.Mushaf
import com.readqurantoday.quran.data.Surahs
import com.readqurantoday.quran.page.appendQuranWord
import com.readqurantoday.quran.settings.Settings
import com.readqurantoday.quran.ui.figures
import com.readqurantoday.quran.ui.markSegment
import com.readqurantoday.quran.ui.openLink
import com.readqurantoday.quran.ui.raise

/**
 * What an ayah means, on a sheet over the page: its translation or the Tafsir al-Muyassar, one ayah at a time with
 * steps either side, as the website's meaning window. Moved on by the recitation while it is open; [closed] hears it go.
 */
class MeaningSheet(private val host: Activity, private val closed: () -> Unit) {

    private val dialog = Dialog(host, R.style.SheetDialog)
    private val view = host.layoutInflater.inflate(R.layout.part_meaning, null)
    private val title = view.findViewById<TextView>(R.id.meaning_title)
    private val tabs = view.findViewById<View>(R.id.meaning_tabs)
    private val translationTab = tabs.findViewById<TextView>(R.id.seg_first)
    private val tafsirTab = tabs.findViewById<TextView>(R.id.seg_second)
    private val pick = view.findViewById<View>(R.id.meaning_pick)
    private val pickLabel = view.findViewById<TextView>(R.id.meaning_pick_label)
    private val pickIcon = view.findViewById<View>(R.id.meaning_pick_icon)
    private val body = view.findViewById<ScrollView>(R.id.meaning_body)
    private val ayahText = view.findViewById<TextView>(R.id.meaning_ayah)
    private val text = view.findViewById<TextView>(R.id.meaning_text)
    private val by = view.findViewById<TextView>(R.id.meaning_by)
    private val face = translationTab.typeface
    private val arabic = Settings.language(host) == "ar"

    private var surah = 1
    private var ayah = 1
    private var offered: List<Meanings.Translation> = Meanings.list
    // Bumped per request, so a slow answer for an ayah left behind is not shown
    private var asked = 0

    val open get() = dialog.isShowing

    init {
        translationTab.setText(R.string.meaning_translation)
        tafsirTab.setText(R.string.meaning_tafsir)
        translationTab.setOnClickListener { choose(tafsir = false) }
        tafsirTab.setOnClickListener { choose(tafsir = true) }
        // Standing alone, not in a card, the two sides are held in one outline
        tabs.setBackgroundResource(R.drawable.seg_track)
        val mute = ColorStateList.valueOf(host.getColor(R.color.chrome_ink))
        for (id in intArrayOf(R.id.meaning_prev, R.id.meaning_next, R.id.meaning_pick_icon)) {
            view.findViewById<ImageView>(id).imageTintList = mute
        }
        view.findViewById<View>(R.id.meaning_prev).setOnClickListener { step(-1) }
        view.findViewById<View>(R.id.meaning_next).setOnClickListener { step(1) }
        pick.setOnClickListener {
            host.pickTranslation(offered, Meanings.chosen(host, offered).id) { id ->
                Settings.setTranslation(host, id)
                render()
            }
        }
        by.setOnClickListener { host.openLink(Meanings.sourceUrl(shownText(), surah, arabic)) }
        // One height for every ayah, so the sheet holds still as they change
        body.layoutParams.height = (host.resources.displayMetrics.heightPixels * BODY_TALL).toInt()
        dialog.setOnDismissListener { closed() }
    }

    /** Shows ayah [ayah] of [surah], raising the sheet the first time. */
    fun show(surah: Int, ayah: Int) {
        this.surah = surah
        this.ayah = ayah
        render()
        if (!dialog.isShowing) {
            host.raise(dialog, view)
            Meanings.catalogue(host) { list ->
                offered = list
                if (dialog.isShowing) render()
            }
        }
    }

    fun close() = dialog.dismiss()

    private fun choose(tafsir: Boolean) {
        Settings.setMeaningTafsir(host, tafsir)
        render()
    }

    // To the ayah either side, on into the next surah or back into the one before
    private fun step(by: Int) {
        val ayahs = Surahs.of(surah)?.ayahs ?: return
        when {
            ayah + by in 1..ayahs -> ayah += by
            by > 0 && surah < Mushaf.SURAHS -> { surah++; ayah = 1 }
            by < 0 && surah > 1 -> { surah--; ayah = Surahs.of(surah)?.ayahs ?: 1 }
            else -> return
        }
        render()
    }

    private fun shownText(): Meanings.Text =
        if (Settings.meaningTafsir(host)) Meanings.tafsir else Meanings.translation(Meanings.chosen(host, offered))

    private fun render() {
        val tafsir = Settings.meaningTafsir(host)
        translationTab.markSegment(!tafsir, face)
        tafsirTab.markSegment(tafsir, face)
        // The ayah's number alone: its surah is the one being read, and the ayah itself is shown below
        title.text = host.getString(if (tafsir) R.string.meaning_of_tafsir else R.string.meaning_of_translation,
            figures(ayah, host.resources))
        ayahText.text = printed(surah, ayah)

        // Whose text it is, on both sides, so the sheet keeps one height; only a translation can be changed
        val chosen = Meanings.chosen(host, offered)
        pickLabel.text = if (tafsir) host.getString(R.string.meaning_muyassar) else listOfNotNull(
            chosen.language(arabic), chosen.name(arabic),
            host.getString(R.string.meaning_complex).takeIf { chosen.complex && chosen.name(arabic) != it }
        ).joinToString(" · ")
        pick.isClickable = !tafsir
        pickIcon.visibility = if (tafsir) View.INVISIBLE else View.VISIBLE
        by.text = source(tafsir, chosen)

        val shown = shownText()
        text.textDirection = if (shown.rtl) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
        text.textAlignment = View.TEXT_ALIGNMENT_TEXT_START
        text.setTextColor(host.getColor(R.color.text_mute))
        text.setText(R.string.loading)
        val want = ++asked
        Meanings.ayah(host, shown, surah, ayah) { got ->
            if (want != asked) return@ayah
            text.setTextColor(host.getColor(if (got != null) R.color.text else R.color.text_mute))
            text.text = got ?: host.getString(R.string.meaning_unreached)
            body.scrollTo(0, 0)
        }
    }

    // The ayah in the mushaf's own glyphs, word by word from the pages it is printed on
    private fun printed(surah: Int, ayah: Int): CharSequence = SpannableStringBuilder().apply {
        val from = Ayat.pageOf(surah, ayah).takeIf { it > 0 } ?: return@apply
        val book = Mushaf.plain
        for (page in from..minOf(from + 1, Mushaf.PAGES)) {
            for (glyphs in book.ayahOn(page, surah, ayah)) appendQuranWord(host, EndPages.Word(page, glyphs), AYAH_SCALE, book)
        }
    }

    // Where the text comes from, under it, which a tap opens; QuranEnc's terms add its title and version
    private fun source(tafsir: Boolean, t: Meanings.Translation): CharSequence {
        val quranEnc = !tafsir && t.source == "quranenc"
        val source = host.getString(if (quranEnc) R.string.source_quranenc else R.string.source_tanzil)
        return SpannableStringBuilder(host.getString(R.string.meaning_source, "")).apply {
            val at = length
            append(source)
            setSpan(UnderlineSpan(), at, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (!quranEnc) return@apply
            t.title(arabic).takeIf { it.isNotEmpty() }?.let { append(" · ").append(it) }
            t.version.takeIf { it.isNotEmpty() }?.let { append(" · ").append(host.getString(R.string.meaning_version, it)) }
        }
    }

    private companion object {
        // The ayah and its meaning's room, as a share of the screen's height
        const val BODY_TALL = 0.4f
        // The ayah's glyphs over the meaning's type size
        const val AYAH_SCALE = 1.5f
    }
}
