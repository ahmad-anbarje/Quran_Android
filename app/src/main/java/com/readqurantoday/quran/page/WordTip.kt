package com.readqurantoday.quran.page

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.ColorUtils
import com.readqurantoday.quran.R

// A small label over one word of the page: how the lit word sounds, under a rule what it means, and a close mark beside
// A video gives its own [body] size for the pronunciation, fitted to its picture; the meaning keeps the same proportion
class WordTip(context: Context, body: Float = context.resources.getDimension(R.dimen.text_body)) {

    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        // The system face: it carries the dotted and macroned Latin letters, and the scripts of the meanings
        typeface = Typeface.DEFAULT
        textSize = body
    }
    private val mean = Paint(text).apply {
        textSize = body * context.resources.getDimension(R.dimen.text_meta) / context.resources.getDimension(R.dimen.text_body)
    }
    private val rule = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ground = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()
    private val cross = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    /** Where the close mark was last drawn, in page coordinates; empty when the label had none. */
    val closeBox = RectF()

    /** Over the word bounded by [left]..[right], [top]..[bottom]; below it when there is no room above. With [closable], a close mark at its end. */
    fun draw(
        canvas: Canvas, said: String?, means: String?,
        left: Float, top: Float, right: Float, bottom: Float,
        minX: Float, maxX: Float, minY: Float,
        ink: Int, paper: Int, closable: Boolean
    ) {
        closeBox.setEmpty()
        val worded = said != null || means != null
        if (!worded && !closable) return
        val padX = text.textSize * 0.55f
        val padY = text.textSize * 0.32f
        val saidTall = if (said != null) text.textSize else 0f
        val meansTall = if (means != null) mean.textSize * LINE else 0f
        val between = if (said != null && means != null) padY * 2 else 0f
        val textW = if (worded) maxOf(said?.let { text.measureText(it) } ?: 0f, means?.let { mean.measureText(it) } ?: 0f) + 2 * padX else 0f
        val textH = tall(said, means)
        // Square and small; the tap around it is wider than it looks (see tipCloseAt)
        val closeW = if (closable) text.textSize * CLOSE_SIDE else 0f
        val w = textW + closeW
        val h = maxOf(textH, closeW)
        // The word's box stops short of its marks above and below, so the label clears them too
        val gap = text.textSize * 0.25f + (bottom - top) * MARK_CLEARANCE

        val cx = ((left + right) / 2f).coerceIn(minX + w / 2f, maxOf(minX + w / 2f, maxX - w / 2f))
        val above = top - gap - h >= minY
        val y0 = if (above) top - gap - h else bottom + gap
        box.set(cx - w / 2f, y0, cx + w / 2f, y0 + h)

        ground.color = ink or 0xFF000000.toInt()
        // Rounder as a pill on one line; a card's corners on two
        val round = if (between > 0f) text.textSize * 0.6f else h / 2f
        canvas.drawRoundRect(box, round, round, ground)
        val textX = box.left + textW / 2f
        var y = y0 + (h - textH) / 2f + padY
        if (said != null) {
            text.color = paper
            canvas.drawText(said, textX, y + saidTall / 2f - (text.ascent() + text.descent()) / 2f, text)
            y += saidTall
        }
        rule.color = ColorUtils.setAlphaComponent(paper, RULE_ALPHA)
        if (between > 0f) {
            canvas.drawRect(box.left + padX, y + between / 2f - 0.5f, box.left + textW - padX, y + between / 2f + 0.5f, rule)
            y += between
        }
        if (means != null) {
            mean.color = ColorUtils.setAlphaComponent(paper, MEANS_ALPHA)
            canvas.drawText(means, textX, y + meansTall / 2f - (mean.ascent() + mean.descent()) / 2f, mean)
        }
        if (closable) {
            closeBox.set(box.right - closeW, y0, box.right, y0 + h)
            // A hairline sets the close mark apart from the words
            if (worded) canvas.drawRect(closeBox.left - 0.5f, y0 + padY, closeBox.left + 0.5f, y0 + h - padY, rule)
            val arm = closeW * CROSS_ARM
            val mx = closeBox.centerX()
            val my = closeBox.centerY()
            cross.color = ColorUtils.setAlphaComponent(paper, MEANS_ALPHA)
            cross.strokeWidth = text.textSize * CROSS_STROKE
            canvas.drawLine(mx - arm, my - arm, mx + arm, my + arm, cross)
            canvas.drawLine(mx - arm, my + arm, mx + arm, my - arm, cross)
        }
    }

    /** How tall the label is with [said] and [means], without the gap to its word; 0 with neither. */
    fun tall(said: String?, means: String?): Float {
        if (said == null && means == null) return 0f
        val padY = text.textSize * 0.32f
        val between = if (said != null && means != null) padY * 2 else 0f
        return (if (said != null) text.textSize else 0f) + between + (if (means != null) mean.textSize * LINE else 0f) + 2 * padY
    }

    private companion object {
        const val MARK_CLEARANCE = 0.25f
        // The meaning's line height over its size, its ink's alpha against the label, and the rule's
        const val LINE = 1.25f
        const val MEANS_ALPHA = 0xE0
        const val RULE_ALPHA = 0x55
        // The close mark: its square's side over the type size, its cross's arm over that side, its stroke over the type
        const val CLOSE_SIDE = 1.5f
        const val CROSS_ARM = 0.16f
        const val CROSS_STROKE = 0.09f
    }
}
