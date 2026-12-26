package com.readqurantoday.quran.page

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.content.res.ResourcesCompat
import com.readqurantoday.quran.R

/** Writes a page's labels with their Arabic numbers in the mushaf's own digits, the rest in the label's face; [grown] enlarges the numbers alone. */
class MushafFigures(context: Context, private val grown: Float = 1f) {

    private val face = ResourcesCompat.getFont(context, R.font.uthmanic_hafs)
    private val digits = Paint()

    fun width(text: String, label: Paint): Float {
        dress(label)
        return runs(text).sumOf { penOf(it, label).measureText(it).toDouble() }.toFloat()
    }

    /** [text] at [x] and the baseline [y], set about [x] as [label] is aligned. */
    fun draw(canvas: Canvas, text: String, x: Float, y: Float, label: Paint) {
        val align = label.textAlign
        val wide = width(text, label)
        var right = when (align) {
            Paint.Align.LEFT -> x + wide
            Paint.Align.CENTER -> x + wide / 2f
            Paint.Align.RIGHT -> x
        }
        val parts = runs(text)
        // Only Arabic labels hold these digits, so their runs go right to left
        label.textAlign = Paint.Align.RIGHT
        digits.textAlign = Paint.Align.RIGHT
        for (part in parts) {
            val pen = penOf(part, label)
            canvas.drawText(part, right, y, pen)
            right -= pen.measureText(part)
        }
        label.textAlign = align
    }

    private fun dress(label: Paint) {
        digits.set(label)
        digits.typeface = face
        digits.textSize = label.textSize * SCALE * grown
        digits.fontFeatureSettings = BARE
    }

    private fun penOf(run: String, label: Paint) = if (run[0] in DIGITS) digits else label

    private fun runs(text: String) = RUN.findAll(text).map { it.value }.toList()

    private companion object {
        val DIGITS = '٠'..'٩'
        val RUN = Regex("[٠-٩]+|[^٠-٩]+")
        // The mushaf's digits fill far less of their em than the app's face, so they are set larger to match it
        const val SCALE = 2.5f
        // Left to itself the font rings every number as an ayah's end
        const val BARE = "'calt' 0, 'liga' 0, 'rlig' 0"
    }
}
