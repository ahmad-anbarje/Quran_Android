package com.readqurantoday.quran.reader

import android.annotation.SuppressLint
import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import android.view.RoundedCorner
import android.view.View
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.RecyclerView
import com.readqurantoday.quran.R
import com.readqurantoday.quran.page.EndPageView
import com.readqurantoday.quran.page.MushafPageView
import com.readqurantoday.quran.page.PageShots

/** The reader's place in the window: edge to edge, its pages clear of the cutout, its bar and player clear of the system's. */
class ReaderWindow(
    private val host: Activity,
    private val pager: RecyclerView,
    private val bar: View,
    private val player: View,
    private val shots: PageShots
) {

    private val bars = WindowInsetsControllerCompat(host.window, host.window.decorView).apply {
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    /* Status-bar height, settled once; everything about page layout follows from it. */
    private var band = 0
    // The pages' room for the status band: the band upright, none on its side
    private var headroom = 0

    /* Navigation-bar inset: keeps player above the nav bar when it is visible. */
    private var foot = 0

    // Kept apart: the page clears only the cutout, the controls clear both
    private var cutTop = 0
    private var cutLeft = 0
    private var cutRight = 0
    private var navLeft = 0
    private var navRight = 0
    // Where the camera stands across the top, and the screen's corner radius, for a head in the status band
    private var camera: ClosedFloatingPointRange<Float>? = null
    private var corner = 0f

    /* Edge-to-edge, as every screen is: system bars hidden while reading, shown on tap. Player is independent. */
    fun dress() {
        // The system and AppCompat layers around the page may still pad for the bars (some devices, or after a theme change), which made the page jump
        var layer = host.findViewById<View>(R.id.root).parent
        while (layer is View && layer !== host.window.decorView) {
            ViewCompat.setOnApplyWindowInsetsListener(layer) { v, insets ->
                v.setPadding(0, 0, 0, 0)
                insets
            }
            layer = layer.parent
        }

        /* Measure the status-bar height once; never recompute on inset change. */
        band = topBand()
        padPage()
        liftBar()

        // The page clears only the camera cutout; the bars are hidden while reading. Measured ignoring visibility so the page never jumps
        ViewCompat.setOnApplyWindowInsetsListener(pager) { _, insets ->
            val cut = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val nav = insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())
            if (cut.top > band) band = cut.top
            cutTop = cut.top
            cutLeft = cut.left
            cutRight = cut.right
            navLeft = nav.left
            navRight = nav.right
            camera = topCamera(insets)
            corner = topCorner(insets)
            padPage()
            liftBar()
            player.setPadding(maxOf(cutLeft, navLeft), 0, maxOf(cutRight, navRight), 0)
            insets
        }

        ViewCompat.setOnApplyWindowInsetsListener(player) { _, insets ->
            foot = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            seatPlayer()
            insets
        }
    }

    // Shows only with the phone's bars, so it clears the status band and side cutouts or keys
    private fun liftBar() {
        bar.setPadding(maxOf(cutLeft, navLeft), band, maxOf(cutRight, navRight), 0)
    }

    /** Upright the cutout is the status band, which the pages fill with their head's tint; on its side it is one edge. */
    fun padPage() {
        val upright = host.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        pager.setPadding(cutLeft, if (upright) 0 else cutTop, cutRight, 0)
        headroom = if (upright) band else 0
        shots.headroom = headroom.toFloat()
        shots.camera = camera
        shots.corner = corner
        for (i in 0 until pager.childCount) roomFor(pager.getChildAt(i))
    }

    /** Gives [page] the room the status band takes above it. */
    fun roomFor(page: View) {
        (page as? MushafPageView)?.let {
            it.headroom = headroom.toFloat()
            it.camera = camera
            it.corner = corner
        }
        (page as? EndPageView)?.headroom = headroom
    }

    // The span across the screen of the cutouts along its top, or null when none is there
    private fun topCamera(insets: WindowInsetsCompat): ClosedFloatingPointRange<Float>? {
        val tops = insets.displayCutout?.boundingRects.orEmpty().filter { it.top <= 0 && it.bottom > 0 }
        if (tops.isEmpty()) return null
        return tops.minOf { it.left }.toFloat()..tops.maxOf { it.right }.toFloat()
    }

    // The larger of the screen's two top corner radii; none before Android 12, which does not report them
    private fun topCorner(insets: WindowInsetsCompat): Float {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return 0f
        val raw = insets.toWindowInsets() ?: return 0f
        return maxOf(
            raw.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0,
            raw.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0
        ).toFloat()
    }

    /** Keeps the player above the navigation bar whenever it is visible. */
    fun seatPlayer() {
        val seat = player.layoutParams as FrameLayout.LayoutParams
        if (seat.bottomMargin == foot) return
        seat.bottomMargin = foot
        player.requestLayout()
    }

    /** The system bars with the reader's controls, or away while reading. Only takes with window focus. */
    fun showBars(on: Boolean) {
        // Without focus the system records the request but never acts, leaving a bare navigation bar
        if (!host.hasWindowFocus()) return
        if (on) bars.show(WindowInsetsCompat.Type.systemBars())
        else bars.hide(WindowInsetsCompat.Type.systemBars())
    }

    // Read once from the system on purpose: taken from insets, it arrives late and the page jumps
    @SuppressLint("DiscouragedApi", "InternalInsetResource")
    private fun topBand(): Int {
        val id = host.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) host.resources.getDimensionPixelSize(id)
               else (24 * host.resources.displayMetrics.density).toInt()
    }

    /** Whether [y] on the screen lies where a swipe pulls the hidden bars in. */
    fun onBarEdge(y: Float): Boolean {
        val insets = ViewCompat.getRootWindowInsets(host.window.decorView) ?: return false
        val bars = insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemBars())
        val gestures = insets.getInsets(WindowInsetsCompat.Type.systemGestures())
        val top = maxOf(bars.top, gestures.top)
        val bottom = maxOf(bars.bottom, gestures.bottom)
        return y < top || y > host.window.decorView.height - bottom
    }
}
