package com.readqurantoday.quran.page

import android.graphics.RectF
import android.os.Build
import android.view.MotionEvent
import androidx.recyclerview.widget.RecyclerView
import com.readqurantoday.quran.data.Mushaf

/** The paper page-turn over the reader's pager: which drags turn a page rather than slide it, and the curl that follows them. */
class PageTurns(
    private val pager: RecyclerView,
    private val curl: PageCurlView,
    private val shots: PageShots,
    private val page: () -> Int,
    private val turned: (Int) -> Unit
) {

    /** Whether pages turn like paper. Turning needs hardware shots, which arrived in Android 9. */
    var on = false
        set(value) { field = value && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P }

    private var dragNext: Boolean? = null

    /** Runs before the pager's own intercept, so the drag direction is known when it asks. */
    val watch = object : RecyclerView.SimpleOnItemTouchListener() {
        private var downX = 0f
        override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.x
                    dragNext = null
                    // A new touch lands the turn still settling, so the next swipe starts from its page
                    curl.finish()
                }
                MotionEvent.ACTION_MOVE ->
                    if (dragNext == null && e.x != downX) dragNext = e.x > downX
            }
            return false
        }
    }

    // Odd pages sit on the right, even on the left: only crossing between spreads flips
    private fun crossesSpread(from: Int, next: Boolean) = if (next) from % 2 == 0 else from % 2 == 1

    /** Whether the drag under way turns the page; tall (scrolling) pages keep the slide. */
    fun turnsHere(): Boolean {
        if (!on) return false
        val next = dragNext ?: return false
        // The closing pages, and the step onto them, slide
        if (page() >= Mushaf.PAGES && (next || page() > Mushaf.PAGES)) return false
        if (!crossesSpread(page(), next)) return false
        val shown = (0 until pager.childCount).mapNotNull { pager.getChildAt(it) as? MushafPageView }
            .firstOrNull { it.page == page() }
        return shown?.scrolls != true
    }

    // Clear the curl two frames after the jump so the pager has drawn the new page (no blink)
    val turner = object : MushafPageView.Turner {
        private var target = 0
        // Bumped per turn, so a finished turn's delayed clear never wipes the next one
        private var turnId = 0

        override fun begin(next: Boolean, x: Float, y: Float): Boolean {
            // Every page holds this turner, cached ones too, so the mode is read here at each drag
            if (!on || !curl.finish()) return false
            turnId++
            val from = page()
            val to = if (next) from + 1 else from - 1
            if (to !in 1..Mushaf.PAGES || !crossesSpread(from, next)) return false
            val w = pager.width - pager.paddingLeft - pager.paddingRight
            val h = pager.height - pager.paddingTop - pager.paddingBottom
            val over = shots.now(from, w, h) ?: return false
            val under = shots.now(to, w, h) ?: return false
            target = to
            val at = RectF(
                pager.left + pager.paddingLeft.toFloat(), pager.top + pager.paddingTop.toFloat(),
                pager.left + pager.paddingLeft.toFloat() + w, pager.top + pager.paddingTop.toFloat() + h
            )
            curl.start(over, under, at, next, x, y)
            return true
        }

        override fun move(x: Float, y: Float) = curl.drag(x, y)

        override fun end(x: Float, y: Float, velocityX: Float, cancelled: Boolean) {
            curl.drag(x, y)
            val toNext = target > page()
            val fling = TURN_FLING_DP * pager.resources.displayMetrics.density
            val flung = if (toNext) velocityX > fling else velocityX < -fling
            val complete = !cancelled && (curl.progress() > PageCurlView.PAST || flung)
            val id = turnId
            curl.settle(complete) { done ->
                if (done) turned(target)
                curl.postOnAnimation { curl.postOnAnimation { if (id == turnId) curl.clear() } }
            }
        }
    }

    private companion object {
        const val TURN_FLING_DP = 400f
    }
}
