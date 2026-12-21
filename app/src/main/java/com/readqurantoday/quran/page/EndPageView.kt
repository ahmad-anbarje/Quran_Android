package com.readqurantoday.quran.page

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.TextPaint
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.readqurantoday.quran.R
import com.readqurantoday.quran.data.EndPages
import com.readqurantoday.quran.data.Mushaf
import com.readqurantoday.quran.settings.Settings
import com.readqurantoday.quran.ui.uiFont

/** One of the mushaf's closing pages, framed as the Quran's pages are, its paragraphs wrapped to fit the frame whole. */
@SuppressLint("ViewConstructor")
class EndPageView(context: Context, private val tapped: () -> Unit) : FrameLayout(context) {

    private val frame = PageFrame()
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = uiFont(context)
    }
    private val dp = resources.displayMetrics.density
    private val rows = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        gravity = Gravity.CENTER_VERTICAL
        // A tap anywhere on the text brings the reader's bars, as on a Quran page
        setOnClickListener { tapped() }
    }
    private var letter = ""

    /** Room at the top for the phone's status band, as on the Quran's pages: the frame's tint fills it. */
    var headroom = 0
        set(value) {
            if (field == value) return
            field = value
            (rows.layoutParams as LayoutParams).topMargin = ((INSET + TEXT_INSET) * dp).toInt() + value
            fitted = -1
            requestLayout()
            invalidate()
        }
    private val blocks = ArrayList<Pair<EndPages.Kind, EndBlock>>()
    // The room the paragraphs were last fitted to
    private var fitted = -1
    private var fittedTall = -1
    private val prose = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.SERIF }
    private val titles = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD) }

    init {
        setWillNotDraw(false)
        val inset = (INSET + TEXT_INSET) * dp
        addView(rows, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT).apply {
            setMargins(inset.toInt(), inset.toInt(), inset.toInt(), (inset + FOOT * dp).toInt())
        })
        setOnClickListener { tapped() }
    }

    /** Shows the closing page at [index], from أ: the printed lines of each paragraph run together and wrap. */
    fun show(index: Int) {
        val page = EndPages.pages.getOrNull(index) ?: return
        letter = page.letter
        setBackgroundColor(Settings.paperColor(context))
        val ink = Settings.inkColor(context)
        prose.color = ink
        titles.color = ink
        rows.removeAllViews()
        blocks.clear()
        var paragraph: SpannableStringBuilder? = null
        fun close() {
            paragraph?.let { blocks.add(EndPages.Kind.LINE to EndBlock(context, it, centred = false, paint = prose)) }
            paragraph = null
        }
        for (line in page.lines) when (line.kind) {
            EndPages.Kind.BASMALAH -> {
                close()
                val basmalah = quran(listOf(EndPages.Word(Mushaf.basmalahPage, BASMALAH)), BASMALAH_SCALE, "-")
                blocks.add(line.kind to EndBlock(context, basmalah, centred = true, paint = prose))
            }
            EndPages.Kind.TITLE -> {
                close()
                blocks.add(line.kind to EndBlock(context, runs(line.parts), centred = true, paint = titles))
            }
            EndPages.Kind.LINE, EndPages.Kind.END -> {
                val text = paragraph ?: SpannableStringBuilder().also { paragraph = it }
                if (text.isNotEmpty()) text.append(' ')
                text.append(runs(line.parts))
                if (line.kind == EndPages.Kind.END) close()
            }
        }
        close()
        for ((_, block) in blocks) rows.addView(block, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        fitted = -1
        requestLayout()
        invalidate()
    }

    // Sized as the page is measured, when its room is known
    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val wide = MeasureSpec.getSize(widthSpec)
        val high = MeasureSpec.getSize(heightSpec)
        if (wide != fitted || high != fittedTall) {
            fitted = wide
            fittedTall = high
            fit((wide - 2 * (INSET + TEXT_INSET) * dp).toInt(), high - headroom - (2 * (INSET + TEXT_INSET) + FOOT) * dp)
        }
        super.onMeasure(widthSpec, heightSpec)
    }

    // One size for the page's text: the largest, up to the reading size, at which all of it fits the frame unscrolled
    private fun fit(wide: Int, high: Float) {
        if (wide <= 0 || high <= 0f || blocks.isEmpty()) return
        var size = resources.getDimension(R.dimen.end_page_text)
        val least = LEAST * dp
        while (size > least && tallAt(wide, size) > high) size -= STEP * dp
        blocks.forEachIndexed { i, (kind, block) ->
            block.size = size * if (kind == EndPages.Kind.TITLE) TITLE_SCALE else 1f
            (block.layoutParams as LinearLayout.LayoutParams).topMargin = if (i == 0) 0 else (size * GAP).toInt()
        }
    }

    // The page's paragraphs stacked at [size], with the gaps between them
    private fun tallAt(wide: Int, size: Float): Float =
        blocks.sumOf { (kind, block) -> block.tallAt(wide, size * if (kind == EndPages.Kind.TITLE) TITLE_SCALE else 1f) }.toFloat() +
            size * GAP * (blocks.size - 1)

    // The text as typed, each Quranic example in the mushaf's own hand, in the brackets it shows
    private fun runs(parts: List<EndPages.Part>): CharSequence = SpannableStringBuilder().apply {
        for (part in parts) when (part) {
            is EndPages.Part.Text -> append(part.text)
            is EndPages.Part.Quran -> append(quran(part.words, WORD_SCALE, part.brackets))
        }
    }

    private fun quran(words: List<EndPages.Word>, scale: Float, brackets: String): CharSequence = SpannableStringBuilder().apply {
        if ('(' in brackets) append("(")
        for (word in words) appendQuranWord(context, word, scale)
        if (')' in brackets) append(")")
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val edge = frameEdge(context) * dp
        val mark = Settings.resolvedAyahColor(context)
        val ink = frameInk(context, mark)
        // The foot band ends on the screen's foot and holds the letter on its middle
        val head = PageTune.BAND.value(context) * dp
        val foot = PageTune.FOOT_BAND.value(context) * dp
        val bottom = height - foot / 2f
        // The page's letter in a cartouche on the frame's foot, as a Quran page's number, the foot's almonds out from it
        label.textSize = LABEL * dp
        label.color = labelInk(context, mark)
        val tall = label.textSize * LABEL_TALL
        val half = label.measureText(letter) / 2f + tall * LABEL_PAD
        val rim = PageFrame.SIDE_BAND * dp
        frame.frame(canvas, left = rim, top = headroom + head, right = width - rim, bottom = height - foot,
            head = head, foot = foot, size = PageFrame.BAND * dp, side = rim, edge = edge, outer = OuterRule.of(context),
            headGaps = emptyList(), footGaps = listOf(LabelGap(width / 2f - half, width / 2f + half, bottom)), ink = ink,
            band = BandInk.of(context, ink, Settings.paperColor(context)))
        frame.label(canvas, width / 2f, bottom, half, tall, edge, ink, cartoucheFill(context, Settings.paperColor(context)))
        canvas.drawText(letter, width / 2f, bottom - (label.ascent() + label.descent()) / 2f, label)
    }

    private companion object {
        // The compact Basmalah in the first page font
        const val BASMALAH = ""
        const val BASMALAH_SCALE = 2.2f
        const val WORD_SCALE = 1.25f
        const val TITLE_SCALE = 1.4f
        // In ems: the gap between paragraphs; in dp: the least size the text shrinks to and the steps it shrinks by
        const val GAP = 0.6f
        const val LEAST = 9f
        const val STEP = 0.25f
        // In dp: the frame's distance from the edge, the text's inside it, the foot left for the letter,
        // and the letter's size
        const val INSET = 10f
        const val TEXT_INSET = 6f
        const val FOOT = 24f
        const val LABEL = 15f
        // The letter's cartouche: its height over the letter's size, and padding either side
        const val LABEL_TALL = 1.6f
        const val LABEL_PAD = 0.5f
    }
}
