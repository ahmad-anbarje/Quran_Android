package com.readqurantoday.quran.reader

import android.app.Activity
import android.app.Dialog
import android.content.res.ColorStateList
import android.text.SpannableStringBuilder
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.readqurantoday.quran.R
import com.readqurantoday.quran.audio.Recite
import com.readqurantoday.quran.audio.WordVoice
import com.readqurantoday.quran.audio.warnIfMuted
import com.readqurantoday.quran.data.EndPages
import com.readqurantoday.quran.data.Mushaf
import com.readqurantoday.quran.data.TajweedFonts
import com.readqurantoday.quran.page.appendQuranWord
import com.readqurantoday.quran.settings.Settings
import com.readqurantoday.quran.ui.notice
import com.readqurantoday.quran.ui.raise

/**
 * A card of one word as the Tajweed edition prints it, large, with only the rules its colours mark.
 * While a recitation plays it is handed each word the reciter reaches; [closed] hears it go.
 */
class TajweedCard(
    private val host: Activity,
    private val playOrPause: (surah: Int, ayah: Int, word: Int) -> Unit,
    private val speedChanged: () -> Unit,
    private val closed: () -> Unit
) {

    private val dialog = Dialog(host, R.style.SheetDialog)
    private val view = host.layoutInflater.inflate(R.layout.part_sheet, null)
    private val rows = view.findViewById<LinearLayout>(R.id.sheet_rows)
    private var shown: IntArray? = null

    val open get() = dialog.isShowing

    init {
        // The word speaks for itself: no title above it
        view.findViewById<TextView>(R.id.sheet_title).visibility = View.GONE
        dialog.setOnDismissListener {
            if (WordVoice.saying) WordVoice.stop()
            closed()
        }
    }

    /** Shows word [word] of [surah]:[ayah] on [page], raising the card the first time; [again] redraws it as it is. */
    fun show(page: Int, surah: Int, ayah: Int, word: Int, again: Boolean = false) {
        val now = intArrayOf(page, surah, ayah, word)
        if (!again && now.contentEquals(shown)) return
        val glyphs = Mushaf.tajweed.glyphsOf(page, surah, ayah, word) ?: return
        val table = Mushaf.tajweed.glyphs(host, page) ?: return
        shown = now
        val ids = glyphs.codePoints().toArray().map { table.id(it) }.filter { it >= 0 }
        val used = TajweedFonts.slotsOf(host, page, ids)
        val rules = RULES.filter { rule -> rule.slots.any { it in used } }

        rows.removeAllViews()
        rows.addView(TextView(host).apply {
            gravity = Gravity.CENTER
            setTextColor(Settings.inkColor(host))
            setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.text_heading))
            val pad = (WORD_PAD * resources.displayMetrics.density).toInt()
            setPadding(0, pad, 0, pad)
            text = SpannableStringBuilder().apply { appendQuranWord(host, EndPages.Word(page, glyphs), WORD_SCALE, Mushaf.tajweed) }
        })
        // Recite from the word, hear it alone, and the recitation's speed, always all three, so the buttons never move
        rows.addView(LinearLayout(host).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_LOCALE
            addView(recite(this, page, surah, ayah, word))
            addView(listen(surah, ayah, word))
            addView(speed(this))
        })
        if (rules.isEmpty()) rows.addView((host.layoutInflater.inflate(R.layout.row_setting_note, rows, false) as TextView).apply {
            setText(R.string.tajweed_word_plain)
        })
        for (rule in rules) rows.addView(host.ruleRow(rows, rule))
        if (!dialog.isShowing) host.raise(dialog, view)
    }

    fun close() = dialog.dismiss()

    // Recites on from this word, or pauses the recitation; then the card shows its buttons as they now stand
    private fun recite(row: LinearLayout, page: Int, surah: Int, ayah: Int, word: Int): View =
        host.layoutInflater.inflate(R.layout.part_word_listen, row, false).apply {
            val sounding = Recite.wantsToPlay()
            contentDescription = host.getString(if (sounding) R.string.stop else R.string.play)
            findViewById<ImageView>(R.id.word_listen_icon).apply {
                // Its shape tells play from pause, so it stays muted with the buttons beside it
                setImageResource(if (sounding) R.drawable.ic_pause else R.drawable.ic_play)
                imageTintList = ColorStateList.valueOf(host.getColor(R.color.chrome_ink))
            }
            (layoutParams as LinearLayout.LayoutParams).marginEnd = (BUTTON_GAP * resources.displayMetrics.density).toInt()
            setOnClickListener {
                playOrPause(surah, ayah, word)
                show(page, surah, ayah, word, again = true)
            }
        }

    // Steps the recitation's speed, as the player's speed button does
    private fun speed(row: LinearLayout): View = host.layoutInflater.inflate(R.layout.part_speed_chip, row, false).apply {
        findViewById<ImageView>(R.id.speed_chip_icon).imageTintList = ColorStateList.valueOf(host.getColor(R.color.chrome_ink))
        val label = findViewById<TextView>(R.id.speed_chip_label)
        label.setText(speedName(host))
        setOnClickListener {
            stepSpeed(host)
            label.setText(speedName(host))
            speedChanged()
        }
    }

    // Hears the word on its own; while a recitation plays it is paused, as the player's Word button does
    private fun listen(surah: Int, ayah: Int, word: Int): View = host.layoutInflater.inflate(R.layout.part_word_listen, rows, false).apply {
        val icon = findViewById<ImageView>(R.id.word_listen_icon)
        WordVoice.warm(host, surah, ayah, word)
        // Muted at rest and accent while the word sounds, as the player's Word button; faded while it is fetched
        fun say() {
            icon.imageTintList = ColorStateList.valueOf(host.getColor(if (WordVoice.saying) R.color.accent else R.color.chrome_ink))
            icon.imageAlpha = if (WordVoice.loading) LOADING_ALPHA else 0xFF
        }
        say()
        setOnClickListener {
            if (WordVoice.loading) return@setOnClickListener
            if (WordVoice.saying) { WordVoice.stop(); return@setOnClickListener }
            if (Recite.wantsToPlay()) Recite.toggle()
            host.warnIfMuted()
            WordVoice.say(host, surah, ayah, word, changed = ::say) { how ->
                say()
                when (how) {
                    WordVoice.End.MISSING -> host.notice(host.getString(R.string.word_missing))
                    WordVoice.End.UNREACHABLE -> host.notice(host.getString(R.string.word_unheard))
                    WordVoice.End.HEARD -> {}
                }
            }
        }
    }
}

// The word drawn three times the sheet's text, with room above and below
private const val WORD_SCALE = 3f
private const val WORD_PAD = 12f
private const val LOADING_ALPHA = 0x66
private const val BUTTON_GAP = 10f
