package com.readqurantoday.quran.page

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.ColorUtils
import kotlin.math.atan2
import com.readqurantoday.quran.R
import com.readqurantoday.quran.settings.isNight

/**
 * The page's frame, after the printed mushaf's: a tinted band between two rules round the text, almonds along its
 * head and foot, and cartouches for its labels.
 */
class PageFrame {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    // Square ends, so the outer rule's sides meet cleanly at the corners
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.SQUARE }
    private val box = RectF()
    private val strip = Path().apply { fillType = Path.FillType.EVEN_ODD }
    private val shape = Path()

    /**
     * The border round the text's box [left], [top], [right], [bottom]: [head] deep above it and [foot] below, [side] wide
     * at its sides, lightly tinted between two rules [edge] thick, at the text and outside (its foot and sides drawn as
     * [outer] says), with almonds [size] across along the middle of the head and the foot, broken where the labels in
     * [headGaps] and [footGaps] stand, all in [ink], the band and almonds in [band].
     */
    fun frame(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, head: Float, foot: Float, size: Float,
              side: Float, edge: Float, outer: OuterRule, headGaps: List<LabelGap>,
              footGaps: List<LabelGap>, ink: Int, band: BandInk) {
        strip.reset()
        strip.addRect(left - side, top - head, right + side, bottom + foot, Path.Direction.CW)
        strip.addRect(left, top, right, bottom, Path.Direction.CW)
        fill.color = band.ground
        canvas.drawPath(strip, fill)
        chain(canvas, left, right, top - head / 2f, headGaps, size, edge, band)
        chain(canvas, left, right, bottom + foot / 2f, footGaps, size, edge, band)

        // The outer rule kept whole inside the band, so it shows even at the screen's edge
        line.color = ink
        line.strokeWidth = edge
        val half = edge / 2f
        box.set(left - side + half, top - head + half, right + side - half, bottom + foot - half)
        canvas.drawLine(box.left, box.top, box.right, box.top, line)
        if (outer.foot) canvas.drawLine(box.left, box.bottom, box.right, box.bottom, line)
        if (outer.left) canvas.drawLine(box.left, box.top, box.left, box.bottom, line)
        if (outer.right) canvas.drawLine(box.right, box.top, box.right, box.bottom, line)
        box.set(left, top, right, bottom)
        canvas.drawRect(box, line)
    }

    // Almonds along [at], broken round each label in [gaps]; near a label set higher or lower they curve to its middle
    private fun chain(canvas: Canvas, from: Float, to: Float, at: Float, gaps: List<LabelGap>, size: Float, edge: Float,
                      band: BandInk) {
        val reach = size * STEP * REACH
        val lift = { x: Float ->
            gaps.minByOrNull { g -> distance(x, g) }?.let { g ->
                val t = (1f - distance(x, g) / reach).coerceIn(0f, 1f)
                (g.mid - at) * t * t * (3f - 2f * t)
            } ?: 0f
        }
        var start = from
        val clear = size * CLEAR
        for (gap in gaps.sortedBy { it.from }) {
            if (gap.from - clear > start) run(canvas, start, gap.from - clear, at, lift, size, edge, band)
            start = maxOf(start, gap.to + clear)
        }
        if (to > start) run(canvas, start, to, at, lift, size, edge, band)
    }

    private fun distance(x: Float, g: LabelGap) = if (x < g.from) g.from - x else if (x > g.to) x - g.to else 0f

    // Whole almonds [size] across from [from] to [to] along [at] raised by [lift], spaced evenly so both ends match, each
    // turned along the curve, a dot between each two
    private fun run(canvas: Canvas, from: Float, to: Float, at: Float, lift: (Float) -> Float, size: Float, edge: Float,
                    band: BandInk) {
        val count = ((to - from) / (size * STEP)).toInt()
        if (count < 1) return
        val step = (to - from) / count
        val a = minOf(step, size * STEP) * ALMOND_LONG / 2f
        val b = size * ALMOND_WIDE / 2f
        for (i in 0 until count) {
            val c = from + step * (i + 0.5f)
            val y = at + lift(c)
            val turn = Math.toDegrees(atan2((lift(c + a) - lift(c - a)).toDouble(), (2f * a).toDouble())).toFloat()
            canvas.save()
            canvas.rotate(turn, c, y)
            shape.reset()
            shape.moveTo(c - a, y); shape.quadTo(c, y - b * 2f, c + a, y); shape.quadTo(c, y + b * 2f, c - a, y)
            shape.close()
            fill.color = band.almond
            canvas.drawPath(shape, fill)
            line.color = band.line
            line.strokeWidth = edge
            canvas.drawPath(shape, line)
            canvas.restore()
            if (i > 0) {
                fill.color = band.line
                val x = from + step * i
                canvas.drawCircle(x, at + lift(x), size * DOT, fill)
            }
        }
    }

    /** A cartouche for a label [half] either side of [centre], [tall] high about [mid], filled with [paper] and edged in [ink]. */
    fun label(canvas: Canvas, centre: Float, mid: Float, half: Float, tall: Float, edge: Float, ink: Int, paper: Int) {
        shape.cartouche(centre, mid, half, tall, box)
        fill.color = paper
        canvas.drawPath(shape, fill)
        line.color = ink
        line.strokeWidth = edge
        canvas.drawPath(shape, line)
    }

    companion object {
        /** The border's usual depth above and below the text, which its almonds are sized for, and its width at the sides, in dp. */
        const val BAND = 8.5f
        const val SIDE_BAND = 3.5f

        // Shares of the almonds' size: an almond's length (of its step), its width, the gap between almonds' centres,
        // the dots between them, and the room left either side of a label
        private const val ALMOND_LONG = 0.8f
        private const val ALMOND_WIDE = 0.42f
        private const val STEP = 1.8f
        private const val DOT = 0.07f
        private const val CLEAR = 0.3f
        // How many almonds out from a label the chain curves to its middle
        private const val REACH = 3f
    }
}

/** A label the band's almonds break round: its cartouche from [from] to [to] across, its middle at [mid]. */
data class LabelGap(val from: Float, val to: Float, val mid: Float)

/** Which of the outer rule's foot and sides are drawn; its head always is. */
data class OuterRule(val foot: Boolean, val left: Boolean, val right: Boolean) {
    companion object {
        fun of(context: Context) = OuterRule(
            foot = PageLine.FOOT.on(context), left = PageLine.LEFT.on(context), right = PageLine.RIGHT.on(context)
        )
    }
}

/** The frame's colour, also the almonds' outline: as a test build set it by hand, else the ayah marks' by day and a quiet grey by night. */
fun frameInk(context: Context, mark: Int): Int =
    PageTint.FRAME.colour(context) ?: if (context.isNight) context.getColor(R.color.frame_night) else mark

/** The band's fill, the almonds' fill, and their outline with the dots between them. */
data class BandInk(val ground: Int, val almond: Int, val line: Int) {
    companion object {
        /**
         * Each as set by hand, else: by day a light tint of the frame with white almonds; by night the page's own, so
         * only the rules and the almonds' outlines show. The almonds are outlined in the frame's colour.
         */
        fun of(context: Context, frame: Int, paper: Int): BandInk {
            val night = context.isNight
            val ground = PageTint.BAND.colour(context) ?: if (night) paper else bandGround(frame, paper)
            val almond = PageTint.ALMOND.colour(context) ?: if (night) paper else context.getColor(R.color.almond_day)
            return BandInk(ground, almond, frame)
        }
    }
}

/** A cartouche's fill: as set by hand, else the page's own. */
fun cartoucheFill(context: Context, paper: Int) = PageTint.CARTOUCHE.colour(context) ?: paper

/** The labels' text: as set by hand, else [own]. */
fun labelInk(context: Context, own: Int) = PageTint.LABEL.colour(context) ?: own

/** The band's colour over the page by day. */
fun bandGround(frame: Int, paper: Int) = ColorUtils.compositeColors(ColorUtils.setAlphaComponent(frame, BAND_TINT), paper)

// The band's tint out of 255
private const val BAND_TINT = 28
