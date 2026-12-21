package com.readqurantoday.quran.page

import android.content.Context
import com.readqurantoday.quran.R
import com.readqurantoday.quran.settings.Settings
import com.readqurantoday.quran.settings.isNight

/** Page measures a test build lets the tester try on the phone while the tuning panel shows; otherwise the defaults. */
enum class PageTune(val label: Int, val default: Int, private val bounds: IntRange, val step: Int, private val unit: Float) {
    BAND(R.string.tune_band, 120, 30..300, 5, 0.1f),
    FOOT_BAND(R.string.tune_foot_band, 240, 30..300, 5, 0.1f),
    LINE(R.string.tune_line, 7, 2..40, 1, 0.1f),
    NIGHT_LINE(R.string.tune_line_night, 7, 2..40, 1, 0.1f),
    RAISE(R.string.tune_raise, -2, -30..30, 1, 1f),
    DROP(R.string.tune_drop, 0, -40..0, 1, 1f),
    HEAD(R.string.tune_head, 0, -30..30, 1, 1f),
    LABELS(R.string.tune_labels, 14, 8..24, 1, 1f),
    NAME(R.string.tune_name, 110, 50..200, 5, 0.01f),
    FOLIO(R.string.tune_folio, 16, 8..28, 1, 1f);

    /** How far it may be set: the top border's move stops at the camera's line, the foot's at the screen's foot. */
    val range: IntRange
        get() = if (this == RAISE) maxOf(bounds.first, TuneReach.raiseLeast)..bounds.last else bounds

    /** The measure in dp, or for the name a share of its size. */
    fun value(ctx: Context): Float = Settings.tune(ctx, name, default) * unit
}

/** The frame's rules' thickness in dp: its day or its night measure. */
fun frameEdge(ctx: Context) = (if (ctx.isNight) PageTune.NIGHT_LINE else PageTune.LINE).value(ctx)

/** The border's colours, each by day and by night, which a test build may set by hand; unset keeps the theme's own. */
enum class PageTint(val dayLabel: Int, val nightLabel: Int) {
    FRAME(R.string.tune_frame_day, R.string.tune_frame_night),
    BAND(R.string.tune_band_day, R.string.tune_band_night),
    ALMOND(R.string.tune_almond_day, R.string.tune_almond_night),
    CARTOUCHE(R.string.tune_cartouche_day, R.string.tune_cartouche_night),
    LABEL(R.string.tune_label_day, R.string.tune_label_night);

    fun key(night: Boolean) = name + if (night) "_NIGHT" else "_DAY"

    /** The colour set for [night] or day, null if none; by default for the mode the page is in. */
    fun colour(ctx: Context, night: Boolean = ctx.isNight) = Settings.tune(ctx, key(night), 0).takeIf { it != 0 }

    fun set(ctx: Context, night: Boolean, colour: Int?) = Settings.setTune(ctx, key(night), colour ?: 0)
}

/** The outer rule's foot and sides, off unless a test build turns them on. */
enum class PageLine(val label: Int) {
    FOOT(R.string.tune_line_foot),
    LEFT(R.string.tune_line_left),
    RIGHT(R.string.tune_line_right);

    fun on(ctx: Context) = Settings.tuneOn(ctx, name, false)
}

/** The top border's reach on this screen, as the page last drawn found it. */
object TuneReach {
    @Volatile var raiseLeast = Int.MIN_VALUE
}
