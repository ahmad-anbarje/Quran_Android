package com.readqurantoday.quran.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.readqurantoday.quran.R
import com.readqurantoday.quran.data.Ayat
import com.readqurantoday.quran.data.EndPages
import com.readqurantoday.quran.data.Mushaf
import com.readqurantoday.quran.page.appendQuranWord
import com.readqurantoday.quran.settings.Settings
import com.readqurantoday.quran.ui.uiFont

/** A run of ayahs as the mushaf prints them, on a picture to share: the surah's name, the words, and where they are from. */
class AyahPicture(private val context: Context) {

    /** Why no picture was made. */
    enum class Failed { TOO_LONG, UNREADABLE }

    class Result(val bitmap: Bitmap?, val failed: Failed?)

    /** Draws [range] in the reader's own page colours. Reads fonts: run off the main thread. */
    fun draw(range: AyahRange): Result {
        Ayat.build(context)
        val words = words(range)
        if (words.isEmpty()) return Result(null, Failed.UNREADABLE)

        val ink = Settings.inkColor(context)
        val text = SpannableStringBuilder().apply { for (w in words) appendQuranWord(context, w, 1f) }
        // The largest type whose lines the tallest picture holds
        val room = MOST_TALL - HEAD - FOOT - 2 * EDGE
        var size = TYPE_MOST
        var lines = lay(text, size, ink)
        while (lines.height > room && size > TYPE_LEAST) {
            size -= TYPE_STEP
            lines = lay(text, size, ink)
        }
        if (lines.height > room) return Result(null, Failed.TOO_LONG)

        val tall = maxOf(WIDE, lines.height + HEAD + FOOT + 2 * EDGE)
        val bitmap = createBitmap(WIDE, tall)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Settings.paperColor(context) or OPAQUE)
        frame(canvas, tall)
        title(canvas, range, ink)
        // The words stand in the middle of the room between the title and the foot
        canvas.withTranslation((EDGE + SIDE).toFloat(), HEAD + EDGE + (tall - HEAD - FOOT - 2 * EDGE - lines.height) / 2f) {
            lines.draw(this)
        }
        foot(canvas, range, tall, ink)
        return Result(bitmap, null)
    }

    // Each ayah's words with the page they are printed on; an ayah may run on past the page it opens on
    private fun words(range: AyahRange): List<EndPages.Word> {
        val out = ArrayList<EndPages.Word>()
        for (ayah in range.from..range.to) {
            val opens = Ayat.pageOf(range.surah.id, ayah)
            if (opens <= 0) return emptyList()
            for (page in opens..minOf(opens + RUN_ON, Mushaf.PAGES)) {
                val here = Mushaf.plain.ayahOn(page, range.surah.id, ayah)
                for (glyphs in here) out.add(EndPages.Word(page, glyphs))
                // Its number closes it
                if (here.isNotEmpty() && Mushaf.marksOn(page).contains(here.last())) break
            }
        }
        return out
    }

    private fun lay(text: CharSequence, size: Float, ink: Int): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = size
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, WIDE - 2 * (EDGE + SIDE))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .build()
    }

    // Two lines round the picture, as a page's frame: a firm one and a fine one inside it
    private fun frame(canvas: Canvas, tall: Int) {
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Settings.resolvedAyahColor(context)
        }
        val at = RectF(EDGE / 2f, EDGE / 2f, WIDE - EDGE / 2f, tall - EDGE / 2f)
        line.strokeWidth = FRAME_FIRM
        canvas.drawRoundRect(at, FRAME_ROUND, FRAME_ROUND, line)
        at.inset(FRAME_GAP, FRAME_GAP)
        line.strokeWidth = FRAME_FINE
        canvas.drawRoundRect(at, FRAME_ROUND - FRAME_GAP, FRAME_ROUND - FRAME_GAP, line)
    }

    // The surah's name in the mushaf's hand: the word سورة, then the name to its left
    private fun title(canvas: Canvas, range: AyahRange, ink: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            typeface = Mushaf.nameTypeface(context)
            textSize = TITLE_TYPE
        }
        val word = String(Character.toChars(Mushaf.SURAH_WORD))
        val name = String(Character.toChars(Mushaf.nameCode(range.surah.id)))
        val wide = paint.measureText(word) + TITLE_GAP + paint.measureText(name)
        val right = (WIDE + wide) / 2f
        val baseline = EDGE + HEAD * TITLE_DOWN
        canvas.drawText(word, right - paint.measureText(word), baseline, paint)
        canvas.drawText(name, right - wide, baseline, paint)
    }

    // Where the ayahs are from, then the app's name and its website, quieter
    private fun foot(canvas: Canvas, range: AyahRange, tall: Int, ink: Int) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            typeface = uiFont(context)
            textAlign = Paint.Align.CENTER
            textSize = REF_TYPE
        }
        val bottom = tall - EDGE
        canvas.drawText(range.reference(context), WIDE / 2f, bottom - FOOT * REF_UP, paint)
        paint.textSize = BRAND_TYPE
        paint.color = ColorUtils.setAlphaComponent(ink, BRAND_ALPHA)
        canvas.drawText(context.getString(R.string.share_brand, context.getString(R.string.app_name)), WIDE / 2f, bottom - FOOT * BRAND_UP, paint)
    }

    private companion object {
        // In pixels of the picture itself, which is made the same on every phone
        const val WIDE = 1080
        const val MOST_TALL = 1920
        const val EDGE = 56
        const val SIDE = 40
        const val HEAD = 190
        const val FOOT = 170

        const val TYPE_MOST = 68f
        const val TYPE_LEAST = 34f
        const val TYPE_STEP = 2f

        const val TITLE_TYPE = 84f
        const val TITLE_GAP = 18f
        const val TITLE_DOWN = 0.68f
        const val REF_TYPE = 36f
        const val REF_UP = 0.56f
        const val BRAND_TYPE = 28f
        const val BRAND_UP = 0.2f
        const val BRAND_ALPHA = 0x99

        const val FRAME_FIRM = 5f
        const val FRAME_FINE = 1.5f
        const val FRAME_GAP = 12f
        const val FRAME_ROUND = 36f

        // Pages past its first an ayah may run on to
        const val RUN_ON = 2
        const val OPAQUE = 0xFF000000.toInt()
    }
}
