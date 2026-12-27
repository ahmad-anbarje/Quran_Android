package com.readqurantoday.quran.page

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.RectF
import android.os.Build
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.DecelerateInterpolator
import android.widget.OverScroller
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.withTranslation
import com.readqurantoday.quran.R
import com.readqurantoday.quran.data.Ayat
import com.readqurantoday.quran.data.Book
import com.readqurantoday.quran.data.Mushaf
import com.readqurantoday.quran.data.Surahs
import com.readqurantoday.quran.data.Titles
import com.readqurantoday.quran.data.wordReading
import com.readqurantoday.quran.data.WordMeaning
import com.readqurantoday.quran.settings.Settings
import com.readqurantoday.quran.ui.figures
import com.readqurantoday.quran.ui.uiFont
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

// One mushaf page drawn from pre-resolved glyphs; each page has its own font
class MushafPageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isSubpixelText = true
        /* No hinting: TrueType instructions distort these pre-shaped outlines. */
        hinting = Paint.HINTING_OFF
        isLinearText = true
    }

    /* Labels around the page (juz, surah name, folio) are chrome, so they wear the app's font. */
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = uiFont(context)
    }

    private val figures = MushafFigures(context)

    // The juz and hizb numbers in the head, as large as the folio below
    private val headFigures = MushafFigures(context, HEAD_DIGITS)

    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isSubpixelText = true
        hinting = Paint.HINTING_OFF
        isLinearText = true
    }

    // The page's frame and the band behind each surah's title, drawn in the page's own colours only, never a trial's
    private val band = SurahBand()
    private val frame = PageFrame()
    private var paperColour = 0
    private val adorned get() = paperTrial == null && markTrial == null

    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isSubpixelText = true
        hinting = Paint.HINTING_OFF
        isLinearText = true
    }

    /* Lit word drawn in ink_lit colour on top of the glow rect. */
    private val litPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isSubpixelText = true
        hinting = Paint.HINTING_OFF
        isLinearText = true
    }

    private var lines: List<Book.Line> = emptyList()
    // The edition this page is drawn from: Tajweed when asked for and its font is here, else plain
    private var book: Book = Mushaf.plain

    /** Whether this page is drawn in the Tajweed edition now. */
    val inTajweed get() = book === Mushaf.tajweed

    /** Set where only the plain page will do, as where its words are cut out by colour. */
    var plainOnly = false
    private var table: Book.Glyphs? = null
    private var font: android.graphics.fonts.Font? = null
    // The page's ayah numbers as the website's medallions, from the Tajweed edition's font; null draws them plain
    private var medalFont: android.graphics.fonts.Font? = null
    // The reader chose the markers' colour, so they are drawn plain in it
    private var ownAyah = false
    private var pageNo = 0

    /** The page on show. */
    val page get() = pageNo

    // Pre-rendered page images, or null to always draw live
    var shots: ((Int, Int, Int) -> Bitmap?)? = null

    // Pinch and pan draw from the shot while fingers are down; the page is redrawn sharp on lift
    private var fingers = false

    /** What a sideways drag turns the page with, when pages turn rather than slide. */
    interface Turner {
        /** A turn toward the next page ([next]) or back, taken at ([x], [y]). False if there is none. */
        fun begin(next: Boolean, x: Float, y: Float): Boolean
        fun move(x: Float, y: Float)
        /** Released at ([x], [y]) moving at [velocityX] px/s, or [cancelled]. */
        fun end(x: Float, y: Float, velocityX: Float, cancelled: Boolean)
    }

    /* Set when pages turn; null when they slide, and the pager takes sideways drags. */
    var turner: Turner? = null

    /** Called when a pinch or a pan of the zoomed page begins: the reader is looking closely. */
    var onCloseLook: (() -> Unit)? = null
    private var turning = false

    /** This page runs taller than the screen and scrolls, so sideways drags must stay the pager's. */
    val scrolls get() = maxScroll > 0f
    private val shotPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    /* Short closing lines are centred with a fixed gap rather than justified. */
    private val centreGap = 0.32f

    /* Words written with an internal space (two glyphs, one word): 0.04em gap. */
    private val innerSpace = 0.04f

    private var padX = 0f
    // padX, or wider when a big screen's page is narrowed to fit its height
    private var side = 0f
    private var padTop = 0f
    private var padBottom = 0f
    private var headBand = 0f

    /** Room at the top for the phone's status band: the head band's tint fills it, the page starts under it. */
    var headroom = 0f
        set(value) {
            if (field == value) return
            field = value
            laidOut = false
            step = 0f
            invalidate()
        }

    /** The camera's span across the top, and the screen's corner radius, so a head in the status band clears both. */
    var camera: ClosedFloatingPointRange<Float>? = null
        set(value) {
            if (field != value) { field = value; invalidate() }
        }
    var corner = 0f
        set(value) {
            if (field != value) { field = value; invalidate() }
        }

    // The head moves up into the status band when there is one deep enough to hold its labels
    private fun headUp() = !previewMode && headroom >= HEAD_UP_MIN * resources.displayMetrics.density

    // Where the first row's slot begins
    private fun textTop() = if (headUp()) upMid() + upTall() / 2f + UP_CLEAR * resources.displayMetrics.density
                            else headroom + padTop + headBand

    // Moved up, the border's top band runs just under the status band and the head's labels sit on its middle
    private fun upMid() = headroom + padTop - PageFrame.BAND * resources.displayMetrics.density / 2f

    private fun upTall() = minOf(headBand * LABEL_TALL, headroom - 2 * HEAD_CLEAR * resources.displayMetrics.density) * UP_TALL

    /* Reused across draws to avoid per-frame allocation. */
    private var ids = IntArray(320)
    private var spots = FloatArray(640)

    /* Ayah markers are drawn in a separate colour from the rest of the line. */
    private var markIds = IntArray(64)
    private var markSpots = FloatArray(128)

    // The box behind a lit word where its own colours are kept, and where it was last drawn
    private val litBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val litBox = RectF()
    private var litLeft = 0f
    private var litRight = 0f

    /* Lit word glyphs, separated so they draw in litPaint on top of the glow. */
    private var litIds = IntArray(64)
    private var litSpots = FloatArray(128)

    /* Bounding box of the lit word, used to draw the optional bg rect. */
    /* Word bounds rebuilt each draw so a tap can name the word under it. */
    private val placed = ArrayList<FloatArray>(200)

    private var litSurah = -1
    private var litAyah = -1
    private var litWord = -1

    private var atSurah = 0
    private var atAyah = 0
    private var atWord = 0

    // An ayah shown briefly after it was picked from search
    private var flashSurah = -1
    private var flashAyah = -1
    private var flashStart = 0L
    private var flashReveal = false
    private val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val flashRect = RectF()

    // --- zoom + pan ---

    private var zoom = 1f
    private var panX = 0f
    private var panY = 0f
    private var dragX = 0f
    private var dragY = 0f

    // A pinch or pan must not reach click listeners, or it lights a word by mistake
    private var pinching = false
    private var panning = false
    private var downX = 0f
    private var downY = 0f
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    // Zoom when the pinch began, so letting go can tell a pinch in from a pinch out
    private var pinchFrom = 1f
    private var settle: ValueAnimator? = null

    private val scaleDetector = ScaleGestureDetector(context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(d: ScaleGestureDetector): Boolean {
                settle?.cancel()
                pinchFrom = zoom
                return true
            }
            override fun onScale(d: ScaleGestureDetector): Boolean {
                val newZoom = (zoom * d.scaleFactor).coerceIn(1f, MAX_ZOOM)
                val dF = newZoom / zoom          // actual factor after clamping
                // Keeps the content under the fingers still: pan = dF*pan + (1-dF)*(focus - center)
                panX = dF * panX + (1f - dF) * (d.focusX - width  / 2f)
                panY = dF * panY + (1f - dF) * (d.focusY - height / 2f)
                zoom = newZoom
                clampPan()
                invalidate()
                return true
            }
            // A pinch in that stops short of full size still means the whole page
            override fun onScaleEnd(d: ScaleGestureDetector) {
                val shrinking = zoom < pinchFrom
                if (zoom < SNAP_EXACT || (shrinking && zoom < SNAP_BACK_ZOOM)) settleToFull()
            }
        }
    )

    private fun settleToFull() {
        settle?.cancel()
        if (zoom == 1f) return
        val fromZoom = zoom
        val fromX = panX
        val fromY = panY
        settle = ValueAnimator.ofFloat(1f, 0f).apply {
            duration = SETTLE_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                val left = it.animatedValue as Float
                zoom = 1f + (fromZoom - 1f) * left
                panX = fromX * left
                panY = fromY * left
                invalidate()
            }
            start()
        }
    }

    private fun clampPan() {
        val maxX = (zoom - 1f) * width  / 2f
        val maxY = (zoom - 1f) * height / 2f
        panX = panX.coerceIn(-maxX, maxX)
        panY = panY.coerceIn(-maxY, maxY)
    }

    // --- shots ---

    /* Draw live even where a shot would do: set only while laying out for a tap. */
    private var forceLive = false

    // This page as it stands with a word lit, taken when a gesture starts; the shared shot has no lit word
    private var held: Bitmap? = null

    // The shot stands in at rest unzoomed and mid-gesture; never on a scrolling page, or zoomed at rest
    private fun shotToDraw(): Bitmap? {
        if (forceLive || maxScroll > 0f || scrollTop != 0f) return null
        val moving = fingers || settle?.isRunning == true
        if (zoom != 1f && !moving) return null
        if (litWord >= 0 || flashAyah > 0) return if (moving) held else null
        return shots?.invoke(pageNo, width, height)
    }

    private fun closeLook() {
        holdLook()
        onCloseLook?.invoke()
    }

    // Without it a page with a lit word redraws every glyph on every frame of a pinch
    private fun holdLook() {
        held = null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        if (litWord < 0 && flashAyah <= 0) return
        if (width == 0 || height == 0 || maxScroll > 0f) return
        val z = zoom; val x = panX; val y = panY
        zoom = 1f; panX = 0f; panY = 0f
        forceLive = true
        val picture = Picture()
        draw(picture.beginRecording(width, height))
        picture.endRecording()
        forceLive = false
        zoom = z; panX = x; panY = y
        held = try {
            Bitmap.createBitmap(picture, width, height, Bitmap.Config.HARDWARE)
        } catch (_: Exception) {
            null
        }
    }

    private fun drawShot(canvas: Canvas, shot: Bitmap) {
        val zoomed = zoom != 1f
        if (zoomed) {
            canvas.save()
            canvas.translate(panX, panY)
            canvas.scale(zoom, zoom, width / 2f, height / 2f)
        }
        canvas.drawBitmap(shot, 0f, 0f, shotPaint)
        if (zoomed) canvas.restore()
    }

    // A shot-only page has no word bounds, so taps need one hidden layout pass; onDraw skips the background
    @SuppressLint("WrongCall")
    private fun ensureLaidOut() {
        if (laidOut || width == 0 || height == 0) return
        forceLive = true
        val scratch = Picture()
        onDraw(scratch.beginRecording(width, height))
        scratch.endRecording()
        forceLive = false
    }

    // Overlapping pre-shaped glyphs leave hairline cracks when magnified; a 1/3px outward stroke closes them
    private fun seamGuard(on: Boolean) {
        val w = if (on) SEAM_STROKE / zoom else 0f
        for (p in arrayOf(paint, markPaint, litPaint, titlePaint)) {
            p.style = if (on) Paint.Style.FILL_AND_STROKE else Paint.Style.FILL
            p.strokeWidth = w
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(e)
        if (tracker == null) tracker = VelocityTracker.obtain()
        tracker?.addMovement(e)

        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // A new touch finishes a running glide at once; end() on a finished one would replay it
                settle?.takeIf { it.isRunning }?.end()
                // A new touch has no picture of its own until it becomes a pinch or a pan
                held = null
                fingers = true
                pinching = false
                panning = false
                scrolling = false
                turning = false
                /* A finger on a moving page stops it, as a hand stops a turning one. */
                flinger.forceFinished(true)
                downX = e.x; downY = e.y
                dragX = e.x; dragY = e.y
            }

            /* A second finger landed: this gesture is a pinch from here on. */
            MotionEvent.ACTION_POINTER_DOWN -> if (!pinching) {
                /* A second finger turns a turn into a pinch: the page falls back. */
                if (turning) {
                    turner?.end(e.x, e.y, 0f, cancelled = true)
                    turning = false
                }
                pinching = true
                closeLook()
                scrolling = false
                dropPress(e)
            }

            MotionEvent.ACTION_MOVE -> {
                if (!pinching && e.pointerCount == 1) {
                    val dx = e.x - dragX
                    val dy = e.y - dragY
                    val turns = turner
                    // A mostly sideways drag on an unzoomed, non-scrolling page turns it; right is next
                    if (turns != null && zoom == 1f && !scrolls && !turning && !panning &&
                        abs(e.x - downX) > slop && abs(e.x - downX) > abs(e.y - downY)
                    ) {
                        if (turns.begin(e.x > downX, downX, downY)) turning = true
                        // A sideways drag is never a tap, even when no turn could start
                        dropPress(e)
                    }
                    if (turning) {
                        turns?.move(e.x, e.y)
                    } else if (zoom > 1f) {
                        /* Only past the slop, so a steady finger is still a press. */
                        if (!panning && (abs(e.x - downX) > slop || abs(e.y - downY) > slop)) {
                            panning = true
                            closeLook()
                            dropPress(e)
                        }
                        if (panning) {
                            panX += dx
                            val wantY = panY + dy
                            panY = wantY
                            clampPan()
                            // Vertical pan the zoomed view cannot take becomes page scroll
                            spill(wantY - panY)
                            invalidate()
                        }
                    } else if (maxScroll > 0f) {
                        // Mostly vertical drags scroll; sideways ones are left to the pager
                        if (!scrolling && abs(e.y - downY) > slop && abs(e.y - downY) > abs(e.x - downX)) {
                            scrolling = true
                            dropPress(e)
                        }
                        if (scrolling) {
                            scrollTop = (scrollTop - dy).coerceIn(0f, maxScroll)
                            invalidate()
                        }
                    }
                }
                dragX = e.x; dragY = e.y
            }

            MotionEvent.ACTION_UP -> {
                if (scrolling) fling()
                if (turning) {
                    val vx = tracker?.let { it.computeCurrentVelocity(1000, flingMax); it.xVelocity } ?: 0f
                    turner?.end(e.x, e.y, vx, cancelled = false)
                    turning = false
                }
                release()
            }

            MotionEvent.ACTION_CANCEL -> {
                if (turning) {
                    turner?.end(e.x, e.y, 0f, cancelled = true)
                    turning = false
                }
                release()
            }
        }

        // Held for the whole gesture, or a pinch passing 1x turns into a page swipe
        parent?.requestDisallowInterceptTouchEvent(zoom > 1f || pinching || panning || scrolling || turning)

        // Clean presses still reach listeners at any zoom
        if (pinching || panning || scrolling || turning) return true
        return super.onTouchEvent(e) || zoom > 1f
    }

    // Divided by zoom: scroll is in page pixels
    private fun spill(over: Float) {
        if (over == 0f || maxScroll <= 0f) return
        scrollTop = (scrollTop - over / zoom).coerceIn(0f, maxScroll)
    }

    /* Let a scroll carry on after the finger leaves, at the speed it left at. */
    private fun fling() {
        val t = tracker ?: return
        t.computeCurrentVelocity(1000, flingMax)
        val vy = t.yVelocity
        if (abs(vy) < flingMin) return
        flinger.fling(0, scrollTop.toInt(), 0, -vy.toInt(), 0, 0, 0, maxScroll.toInt())
        postInvalidateOnAnimation()
    }

    private fun release() {
        tracker?.recycle()
        tracker = null
        /* The gesture drew from the shot; the page it leaves is drawn sharp. */
        fingers = false
        if (zoom != 1f) invalidate()
    }

    /* Tell the View the press is over, so no click or long-click comes of it. */
    private fun dropPress(e: MotionEvent) {
        cancelLongPress()
        val cancel = MotionEvent.obtain(e)
        cancel.action = MotionEvent.ACTION_CANCEL
        super.onTouchEvent(cancel)
        cancel.recycle()
    }

    // screen → canvas coordinate (inverse of the scale+translate transform in onDraw)
    private fun toCanvas(screen: Float, pan: Float, size: Float): Float =
        if (zoom == 1f) screen else (screen - pan - size / 2f) / zoom + size / 2f

    init {
        val d = resources.displayMetrics.density
        padX      = PAD_X      * d
        padTop    = PAD_TOP    * d
        padBottom = PAD_BOTTOM * d
        headBand  = HEAD_BAND  * d
        // dp, not sp: the labels belong to the page, which the phone's font size does not resize
        label.textSize = PageTune.LABELS.value(context) * d
    }

    /* The style version this view last dressed at. -1 so the first draw dresses. */
    private var dressedAt = -1

    // Read when dressing, not per frame: a pinch redraws the page 60 times a second
    private var inkSpread = 0f
    private var markSpread = 0f
    private var labelSpread = 0f
    private var litSpread = 0f

    // Depends only on the page, so built once in show()
    private var lineWords: List<List<String>> = emptyList()
    private var pageMarks = ""
    private var headJuz = ""
    private var headPage = ""
    // The hizb mark where one begins, else the page: never both, since the page number is also at the foot
    private var headSide = ""
    private var headSurah = 0
    private var folioText = ""

    /* The glyph and position for one title glyph, reused rather than allocated per draw. */
    private val oneId = IntArray(1)
    private val oneSpot = FloatArray(2)

    // --- page geometry and scrolling ---

    // Type is sized by width (by height when that fits a big screen whole); rows share the height, or keep upright proportions and scroll
    private var body = 0f
    private var step = 0f

    // Rows are fixed by the mushaf; only draw size and scroll change
    private var pageTall = 0f
    private var scrollTop = 0f
    private val maxScroll get() = (pageTall - height).coerceAtLeast(0f)

    // A lit word waits to be revealed until words are placed
    private var scrolling = false
    private var tracker: VelocityTracker? = null
    private val flinger = OverScroller(context)
    private val flingMin = ViewConfiguration.get(context).scaledMinimumFlingVelocity.toFloat()
    private val flingMax = ViewConfiguration.get(context).scaledMaximumFlingVelocity.toFloat()
    private var revealPending = false

    private fun layOut() {
        val wide = width - 2 * padX
        if (wide <= 0f) return
        body = (wide / book.emWidth).toFloat()
        side = padX
        val top = textTop()
        val fit = (height - top - padBottom) / GRID
        // Too wide for its height: narrow the page to fit whole, unless that shrinks the type below a phone's
        val fitted = fit * TALL_FROM
        if (!previewMode && fit > 0f && body > fitted && fitted >= MIN_FIT_BODY * resources.displayMetrics.density) {
            body = fitted
            side = (width - body * book.emWidth.toFloat()) / 2f
        }
        step = if (previewMode || (fit > 0f && body / fit <= TALL_FROM)) fit else body / READING_ROW
        pageTall = if (previewMode) height.toFloat() else top + step * GRID + padBottom
        scrollTop = scrollTop.coerceIn(0f, maxScroll)
    }

    // Word bounds are in page coordinates, so built once per page or size change
    private var laidOut = false

    // Unsaved picker colours for the preview line; null uses the saved setting
    private var litTrial: Int? = null
    private var markTrial: Int? = null
    private var inkTrial: Int? = null
    private var paperTrial: Int? = null

    /** Show these colours instead of the saved ones, until called again with nulls. */
    fun tryOn(lit: Int? = null, mark: Int? = null, ink: Int? = null, paper: Int? = null) {
        litTrial = lit
        markTrial = mark
        inkTrial = ink
        paperTrial = paper
        dress()
        invalidate()
    }

    /* Re-read colours on every page bind; a view is reused across theme changes. */
    private fun dress() {
        /* Taken before the reads, so a change landing mid-dress is caught next draw. */
        dressedAt = Settings.styleVersion
        paperColour = paperTrial ?: Settings.paperColor(context)
        setBackgroundColor(paperColour)
        label.textSize = PageTune.LABELS.value(context) * resources.displayMetrics.density
        paint.color = inkTrial ?: Settings.inkColor(context)
        // The juz, hizb and page labels take the surah titles' ink, so the head reads as one
        label.color = inkTrial ?: labelInk(context, Settings.inkColor(context))
        markPaint.color = markTrial ?: Settings.resolvedAyahColor(context)
        // Surah titles and the Basmalah are the page's own words, so they take the page's ink
        titlePaint.color = inkTrial ?: Settings.inkColor(context)
        litPaint.color = litTrial ?: Settings.highlightColor(context)
        litBoxPaint.color = ColorUtils.setAlphaComponent(litPaint.color, LIT_BOX_ALPHA)
        inkSpread = spread(Settings.inkWeight(context))
        markSpread = spread(Settings.ayahWeight(context))
        ownAyah = Settings.ownAyahColor(context)
        litSpread = spread(Settings.litWeight(context))
        labelSpread = spread(Settings.labelWeight(context))
        label.style = if (labelSpread > 0f) Paint.Style.FILL_AND_STROKE else Paint.Style.FILL
        // Never fake bold: it tears these glyphs. drawRun thickens by dilation instead
        paint.isFakeBoldText = false
        markPaint.isFakeBoldText = false
        litPaint.isFakeBoldText = false
        litPaint.strokeWidth = 0f
        litPaint.style = Paint.Style.FILL
    }

    fun flash(surah: Int, ayah: Int) {
        held = null
        flashSurah = surah
        flashAyah = ayah
        flashStart = SystemClock.uptimeMillis()
        flashReveal = maxScroll > 0f
        invalidate()
    }

    // Soft band behind each line of the flashed ayah: held, then faded out
    private fun drawFlash(canvas: Canvas) {
        if (flashAyah <= 0 || !laidOut) return
        val age = SystemClock.uptimeMillis() - flashStart
        if (age >= FLASH_HOLD_MS + FLASH_FADE_MS) {
            flashAyah = -1
            flashSurah = -1
            return
        }
        val fade = if (age <= FLASH_HOLD_MS) 1f else 1f - (age - FLASH_HOLD_MS).toFloat() / FLASH_FADE_MS
        val colour = Settings.highlightColor(context)
        flashPaint.color = (colour and 0x00FFFFFF) or ((FLASH_ALPHA * fade).toInt() shl 24)
        val pad = step * 0.08f
        val round = step * 0.18f
        var lineY = Float.NaN
        for (w in placed) {
            if (w[4].toInt() != flashSurah || w[5].toInt() != flashAyah) continue
            if (w[2] != lineY) {
                if (!lineY.isNaN()) canvas.drawRoundRect(flashRect, round, round, flashPaint)
                lineY = w[2]
                flashRect.set(w[0], w[2] - pad, w[1], w[3] + pad)
            } else {
                flashRect.left = minOf(flashRect.left, w[0])
                flashRect.right = maxOf(flashRect.right, w[1])
            }
        }
        if (!lineY.isNaN()) canvas.drawRoundRect(flashRect, round, round, flashPaint)
        postInvalidateOnAnimation()
    }

    // On a page that scrolls, bring the flashed ayah's first word into view
    private fun revealFlash() {
        flashReveal = false
        val w = placed.firstOrNull { it[4].toInt() == flashSurah && it[5].toInt() == flashAyah } ?: return
        if (w[2] >= scrollTop + step && w[3] <= scrollTop + height - step) return
        val target = (w[2] - height / 3f).coerceIn(0f, maxScroll)
        flinger.forceFinished(true)
        flinger.startScroll(0, scrollTop.toInt(), 0, (target - scrollTop).toInt(), REVEAL_MS)
        postInvalidateOnAnimation()
    }

    fun light(surah: Int, ayah: Int, word: Int) {
        if (surah == litSurah && ayah == litAyah && word == litWord) return
        // The picture taken for a gesture shows the old mark
        held = null
        litSurah = surah
        litAyah = ayah
        litWord = word
        /* On a scrolling page, recitation must not run off the bottom of the screen. */
        revealPending = word >= 0 && maxScroll > 0f
        invalidate()
    }

    // Scrolls a lit word to about a third down, so the lines about to be read show too
    private fun reveal() {
        revealPending = false
        if (maxScroll <= 0f) return
        val w = placed.firstOrNull {
            it[4].toInt() == litSurah && it[5].toInt() == litAyah && it[6].toInt() == litWord
        } ?: return

        val wordTop = w[2]
        val wordBottom = w[3]
        if (wordTop >= scrollTop + step && wordBottom <= scrollTop + height - step) return

        val target = (wordTop - height / 3f).coerceIn(0f, maxScroll)
        flinger.forceFinished(true)
        flinger.startScroll(0, scrollTop.toInt(), 0, (target - scrollTop).toInt(), REVEAL_MS)
        postInvalidateOnAnimation()
    }

    override fun computeScroll() {
        if (flinger.computeScrollOffset()) {
            scrollTop = flinger.currY.toFloat().coerceIn(0f, maxScroll)
            postInvalidateOnAnimation()
        }
    }

    fun wordUnder(x: Float, y: Float): IntArray? {
        ensureLaidOut()
        val cx = toCanvas(x, panX, width.toFloat())
        /* Undo the zoom, then the scroll: the word bounds are in page coordinates. */
        val cy = toCanvas(y, panY, height.toFloat()) + scrollTop
        for (w in placed) {
            if (cx >= w[0] && cx <= w[1] && cy >= w[2] && cy <= w[3]) {
                return intArrayOf(w[4].toInt(), w[5].toInt(), w[6].toInt())
            }
        }
        return null
    }

    /** Whether this word is on this page. */
    fun holds(surah: Int, ayah: Int, word: Int): Boolean {
        ensureLaidOut()
        return placed.any { it[4].toInt() == surah && it[5].toInt() == ayah && it[6].toInt() == word }
    }

    /** The page's first ayah word as surah, ayah, word; null if it has none. */
    fun firstWord(): IntArray? {
        ensureLaidOut()
        val w = placed.firstOrNull { it[5] > 0f && it[6] >= 0f } ?: return null
        return intArrayOf(w[4].toInt(), w[5].toInt(), w[6].toInt())
    }

    /** When true, onDraw renders only the first text line centered in the view. */
    var previewMode = false

    /** In a preview, whether the word's label and the Tajweed colours show too, as the reader has set them. */
    var previewAsRead = false

    fun show(page: Int) {
        dress()
        /* A recycled view arrives still holding the last reader's zoom. */
        settle?.cancel()
        held = null
        zoom = 1f; panX = 0f; panY = 0f
        pageNo = page
        openBook()
        val juz = Surahs.juzOfPage(page)
        headJuz = if (juz > 0) context.getString(R.string.head_juz, figures(juz, resources)) else ""
        headPage = context.getString(R.string.head_page, figures(page, resources))
        // As the printed mushaf's margin: named only on the page where the hizb or one of its quarters begins
        headSide = Surahs.quarterOn(page)?.let { (hizb, part) ->
            context.getString(HIZB_MARKS[part], figures(hizb, resources))
        } ?: headPage
        // A page that opens with a surah's own title needs no name above it
        val opensWithTitle = lines.firstOrNull { it.kind == "surah" || it.kind == "ayah" }?.kind == "surah"
        headSurah = if (opensWithTitle) 0 else Surahs.headOfPage(page)?.id ?: 0
        folioText = figures(page, resources)
        laidOut = false

        /* A page, new or recycled, opens at its top. */
        flinger.forceFinished(true)
        scrollTop = 0f
        revealPending = false

        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        /* Word bounds were placed for the old size. */
        laidOut = false

        // Rotation keeps the top row, measured in rows; a lit word then takes priority
        val top = textTop()
        val row = if (step > 0f && scrollTop > top) (scrollTop - top) / step else -1f
        flinger.forceFinished(true)
        layOut()
        scrollTop = if (row >= 0f) (top + row * step).coerceIn(0f, maxScroll) else 0f
        revealPending = litWord >= 0
    }

    // The page's lines and fonts from the edition it should be drawn from now
    private fun openBook() {
        book = bookFor(pageNo)
        lines = book.lines(pageNo)
        table = book.glyphs(context, pageNo)
        font = book.font(context, pageNo)
        paint.typeface = book.face(context, pageNo)
        lineWords = lines.map { line -> line.words.map { it.joinToString(" ") } }
        pageMarks = book.marksOn(pageNo)
        medalFont = if (book === Mushaf.plain) Mushaf.medalFont(context, pageNo) else null
        laidOut = false
        step = 0f
    }

    // Tajweed when it is on, except where only the plain page will do
    private fun bookFor(page: Int): Book =
        if (plainOnly || (previewMode && !previewAsRead) || !Settings.tajweed(context)) Mushaf.plain else Mushaf.tajweed

    override fun onDraw(canvas: Canvas) {
        // The view may have been cached when the style changed, with no bind to tell it
        if (dressedAt != Settings.styleVersion) {
            dress()
            // Medallions come back once the markers' own colour is reset
            if (pageNo > 0 && book === Mushaf.plain) medalFont = Mushaf.medalFont(context, pageNo)
        }
        // Tajweed switched, or a page's coloured font just arrived
        if (pageNo > 0 && bookFor(pageNo) !== book) openBook()
        val glyphs = table ?: return
        if (lines.isEmpty()) return

        val wide = width - 2 * padX
        if (wide <= 0) return

        if (previewMode) {
            /* Type size = width / ems-per-full-line. Every line starts here and shrinks from it. */
            val inset = if (previewAsRead) PREVIEW_INSET * resources.displayMetrics.density else 0f
            drawPreviewLine(canvas, glyphs, padX + inset, wide - 2 * inset, (wide / book.emWidth).toFloat())
            return
        }

        if (step <= 0f) layOut()

        val shot = shotToDraw()
        if (shot != null) {
            drawShot(canvas, shot)
            return
        }

        val top = textTop()
        val left = side
        val measure = width - 2 * side

        /* Zoom about the screen, then the page slid up by however far it is scrolled. */
        val moved = zoom != 1f || scrollTop != 0f
        if (moved) canvas.save()
        if (zoom != 1f) {
            canvas.translate(panX, panY)
            canvas.scale(zoom, zoom, width / 2f, height / 2f)
        }
        if (scrollTop != 0f) canvas.translate(0f, -scrollTop)
        // Seam guard on for large type by zoom or by pixel size, moving frames included, or cracks show mid-pinch
        seamGuard(zoom > SEAM_ZOOM || body * zoom > SEAM_FROM_PX)
        drawFlash(canvas)
        runningHead(canvas, left, measure)
        folio(canvas)

        atSurah = Ayat.surahAt(pageNo)
        atAyah = Ayat.ayahAt(pageNo)
        atWord = Ayat.wordAt(pageNo)
        if (!laidOut) placed.clear()

        paint.textSize = body
        val centreOffset = -(paint.ascent() + paint.descent()) / 2f

        var slot = 0
        for (i in lines.indices) {
            if (slot >= GRID) break
            val line = lines[i]
            val y = top + step * slot + step / 2f + centreOffset
            slot++
            when (line.kind) {
                "surah" -> if (line.surah > 0) {
                    atSurah = line.surah
                    atAyah = 1
                    atWord = 0
                    val mid = y - centreOffset
                    // As large as the text, unless its marks would then touch the cartouche
                    val size = minOf(body, band.titleRoom(step * BAND_TALL) / Titles.TALL)
                    if (adorned) band.draw(canvas, left + measure / 2f, mid, measure, step * BAND_TALL,
                        Mushaf.titles.width(context, line.surah) * size, adornInk(), paperColour)
                    title(canvas, Mushaf.titles, line.surah, left + measure / 2f, size, mid + Titles.RISE * size)
                }
                "basmalah" -> basmalah(canvas, lineWords[i], left + measure / 2f, body, y)
                else -> if (line.words.isNotEmpty()) {
                    drawLine(canvas, lineWords[i], glyphs, left, measure, body, y, step)
                }
            }
        }
        val firstLayout = !laidOut
        laidOut = true
        tipLitWord(canvas, top)
        seamGuard(false)
        if (moved) canvas.restore()
        // Bounds only exist after the first draw, so the flash starts on the next frame
        if (firstLayout && flashAyah > 0) postInvalidateOnAnimation()
        if (flashReveal && laidOut) revealFlash()

        /* Now that the words are placed, bring a newly lit one into view if it is not. */
        if (revealPending) reveal()
    }

    private val tip by lazy { WordTip(context) }

    /** Whether the lit word's label carries its close mark; the reader drops it while a recitation sounds. */
    var tipClosable = true
        set(value) {
            if (field != value) { field = value; invalidate() }
        }

    // The lit word's transliteration, when the reader has it on; drawn last so it sits over the lines
    private fun tipLitWord(canvas: Canvas, top: Float) {
        if (litWord < 0) return
        // A video's frames carry what the video asked for, the sound and the meaning each on its own, and nothing to tap
        val own = context as? Settings.OwnPhonetics
        val video = own != null
        val worded = Settings.translit(context)
        val said = if (worded) wordReading(context).of(litSurah, litAyah, litWord) else null
        val means = if (own?.meaning ?: worded) WordMeaning.of(context, litSurah, litAyah, litWord) else null
        if (video && said == null && means == null) return
        val w = placed.firstOrNull {
            it[4].toInt() == litSurah && it[5].toInt() == litAyah && it[6].toInt() == litWord
        } ?: return
        tip.draw(
            canvas, said, means,
            left = w[0], top = w[2], right = w[1], bottom = w[3],
            minX = side, maxX = width - side, minY = maxOf(top, scrollTop),
            ink = paint.color, paper = paperTrial ?: Settings.paperColor(context),
            closable = !video && tipClosable
        )
    }

    /** Whether a tap at ([x], [y]) on screen lands on the close mark of the lit word's label. */
    fun tipCloseAt(x: Float, y: Float): Boolean {
        if (litWord < 0 || tip.closeBox.isEmpty) return false
        val cx = toCanvas(x, panX, width.toFloat())
        val cy = toCanvas(y, panY, height.toFloat()) + scrollTop
        // A little past the mark's edges, so a fingertip need not be exact
        val slack = resources.getDimension(R.dimen.tip_close_slack) / zoom
        val box = tip.closeBox
        return cx >= box.left - slack && cx <= box.right + slack && cy >= box.top - slack && cy <= box.bottom + slack
    }

    /* Renders exactly one line (the first text line) centered vertically — used in settings preview. */
    private fun drawPreviewLine(canvas: Canvas, glyphs: Book.Glyphs, left: Float, measure: Float, body: Float) {
        paint.textSize = body
        val centreOffset = -(paint.ascent() + paint.descent()) / 2f
        // Set low where the word's label may stand over it
        val y = height * (if (previewAsRead) PREVIEW_LOW else 0.5f) + centreOffset

        // The head and the folio are in the preview too, since they take the page's ink
        val under = if (previewAsRead) previewFrame(canvas, left, measure) else 0f.also { previewLabels(canvas, left, measure) }

        atSurah = Ayat.surahAt(pageNo)
        atAyah  = Ayat.ayahAt(pageNo)
        atWord  = Ayat.wordAt(pageNo)
        if (!laidOut) placed.clear()

        for (i in lines.indices) {
            val line = lines[i]
            when (line.kind) {
                "surah" -> if (line.surah > 0) { atSurah = line.surah; atAyah = 1; atWord = 0 }
                "basmalah" -> { /* skip */ }
                else -> if (line.words.isNotEmpty()) {
                    /* Auto-light the first word of the line so all style settings are visible. */
                    litSurah = atSurah
                    litAyah  = atAyah
                    litWord  = atWord
                    drawLine(canvas, lineWords[i], glyphs, left, measure, body, y, slot = body / READING_ROW)
                    laidOut = true
                    if (previewAsRead) tipLitWord(canvas, under)
                    return
                }
            }
        }
    }

    // The page's labels in their cartouches, and its frame when that is on, round the preview; returns where the head ends
    private fun previewFrame(canvas: Canvas, left: Float, measure: Float): Float {
        thicken()
        val d = resources.displayMetrics.density
        val edge = d * frameEdge(context)
        val ink = adornInk()
        val fill = cartoucheFill(context, paperColour)
        val band = PageTune.BAND.value(context) * d
        val footBand = PageTune.FOOT_BAND.value(context) * d
        val inset = PREVIEW_INSET * d
        val tall = headBand * LABEL_TALL * UP_TALL
        val pad = tall * LABEL_PAD
        val mid = inset + tall / 2f
        val foot = height - inset - footBand / 2f
        val titleSize = nameSize(label.textSize, tall)
        val juzHalf = headFigures.width(headJuz, label) / 2f + pad
        val surahHalf = nameWidth(headSurah, titleSize) / 2f + pad
        val juzAt = left + measure - juzHalf
        val surahAt = left + surahHalf

        if (Settings.pageFrame(context)) {
            val inner = inset + PageFrame.SIDE_BAND * d
            frame.frame(canvas, left = inner, top = mid + band / 2f, right = width - inner, bottom = foot - footBand / 2f,
                head = band, foot = footBand, size = PageFrame.BAND * d, side = PageFrame.SIDE_BAND * d, edge = edge,
                outer = OuterRule(foot = true, left = true, right = true),
                headGaps = listOf(
                    LabelGap(juzAt - juzHalf, juzAt + juzHalf, mid), LabelGap(surahAt - surahHalf, surahAt + surahHalf, mid)
                ),
                footGaps = listOf(folioGap().copy(mid = foot)), ink = ink, band = BandInk.of(context, ink, paperColour))
        }
        label.textAlign = Paint.Align.CENTER
        frame.label(canvas, juzAt, mid, juzHalf, tall, edge, ink, fill)
        headFigures.draw(canvas, headJuz, juzAt, mid - (label.ascent() + label.descent()) / 2f, label)
        frame.label(canvas, surahAt, mid, surahHalf, tall, edge, ink, fill)
        headName(canvas, headSurah, surahAt, titleSize, mid)
        folioAt(canvas, foot)
        return mid + tall / 2f
    }

    // A page's figures, drawn small at the edges of the preview
    private fun previewLabels(canvas: Canvas, left: Float, measure: Float) {
        thicken()
        val edge = label.textSize * 0.9f
        label.textAlign = Paint.Align.RIGHT
        figures.draw(canvas, headJuz, left + measure, edge, label)
        label.textAlign = Paint.Align.LEFT
        figures.draw(canvas, headPage, left, edge, label)
        label.textAlign = Paint.Align.CENTER
        figures.draw(canvas, folioText, left + measure / 2f, height - edge * 0.4f, label)
    }

    /* One line fitted to the measure, right to left. Short lines are centred. */
    /* [words] is the line's words, each joined from its parts — built once per page in show(). */
    private fun drawLine(
        canvas: Canvas,
        words: List<String>,
        glyphs: Book.Glyphs,
        left: Float,
        measure: Float,
        body: Float,
        y: Float,
        slot: Float
    ) {

        var size = body
        var natural = lineWidth(words, glyphs, size)
        if (natural <= 0f) return

        if (natural > measure) {
            size = body * (measure / natural) * 0.995f
            natural = lineWidth(words, glyphs, size)
        }

        val gaps = words.size - 1
        val spare = (measure - natural).coerceAtLeast(0f)
        val short = natural < measure * book.centreBelow
        val gap = when {
            gaps <= 0 -> 0f
            short -> minOf(centreGap * size, spare / gaps)
            else -> spare / gaps
        }

        paint.textSize = size

        val start = if (short) left + (measure + natural + gap * gaps) / 2f else left + measure

        val scale = size / glyphs.upem
        val marks = pageMarks
        // Every number on the page a medallion, or none: a trial colour or the reader's own shows them plain
        val medals = medalFont.takeIf { markTrial == null && !ownAyah }
        var x = start
        var n = 0
        var m = 0
        var litN = 0

        /* Save state before the loop for the API < 31 fallback path. */
        val fbSurah0 = atSurah
        val fbAyah0  = atAyah
        val fbWord0  = atWord

        for (word in words) {
            val isMark = word.isNotEmpty() && marks.contains(word)

            val ofSurah = atSurah
            val ofAyah = atAyah
            val ofWord = if (isMark) -1 else atWord

            /* Detect lit word before collecting glyphs so we can route them correctly. */
            val isLit = !isMark && ofSurah == litSurah && ofAyah == litAyah && ofWord == litWord

            val began = x
            if (isLit) litRight = x
            var pen = x
            var i = 0
            while (i < word.length) {
                val cp = word.codePointAt(i)
                i += Character.charCount(cp)

                val id = glyphs.id(cp)
                if (id < 0) {
                    /* Space inside a word — no glyph, draw a gap. */
                    pen -= innerSpace * size
                    continue
                }

                val advance = glyphs.advance(cp) * scale
                if (isMark) {
                    if (m * 2 + 1 >= markSpots.size) growMarks()
                    val medal = if (medals != null) Mushaf.medal(context, pageNo, cp) else null
                    markIds[m] = medal?.id ?: id
                    // The medallion centred where the plain number stood
                    markSpots[m * 2] = pen - advance + (medal?.let { advance - it.advance * size / it.upem } ?: 0f) / 2f
                    markSpots[m * 2 + 1] = y
                    m++
                    pen -= advance
                    continue
                }
                /* Lit word goes to separate arrays so it can be drawn in ink_lit colour. */
                if (isLit) {
                    if (litN * 2 + 1 >= litSpots.size) growLit()
                    litIds[litN] = id
                    litSpots[litN * 2] = pen - advance
                    litSpots[litN * 2 + 1] = y
                    litN++
                } else {
                    if (n * 2 + 1 >= spots.size) grow()
                    ids[n] = id
                    spots[n * 2] = pen - advance
                    spots[n * 2 + 1] = y
                    n++
                }
                pen -= advance
            }

            if (isLit) litLeft = pen
            if (!isMark) {
                if (!laidOut) {
                    val top = y - slot * 0.44f
                    val bottom = y + slot * 0.24f
                    placed.add(floatArrayOf(pen, began, top, bottom, ofSurah.toFloat(), ofAyah.toFloat(), ofWord.toFloat()))
                }
                atWord++
            } else {
                atAyah++
                atWord = 0
            }

            x = pen - gap
        }
        if (n == 0 && m == 0 && litN == 0) return

        // In Tajweed the lit word keeps its colours, a soft box behind it showing which it is
        val keepColours = book === Mushaf.tajweed
        val litPen = if (keepColours) paint else litPaint
        if (litN > 0 && keepColours) {
            litBox.set(litLeft - gap / 2f, y - slot * 0.44f, litRight + gap / 2f, y + slot * 0.28f)
            canvas.drawRoundRect(litBox, slot * LIT_ROUND, slot * LIT_ROUND, litBoxPaint)
        }

        val face = font
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && face != null) {
            if (n > 0) drawRun(canvas, face, ids, spots, n, paint, inkSpread)
            if (m > 0) {
                markPaint.textSize = size
                // A medallion carries its own colours and weight
                if (medals != null) drawRun(canvas, medals, markIds, markSpots, m, markPaint, 0f)
                else drawRun(canvas, face, markIds, markSpots, m, markPaint, markSpread)
            }
            if (litN > 0) {
                litPen.textSize = size
                drawRun(canvas, face, litIds, litSpots, litN, litPen, if (keepColours) inkSpread else litSpread)
            }
        } else {
            // API < 31 has no glyph runs, so it falls back to text, thickened by the same nudging
            markPaint.textSize = size
            markPaint.typeface = paint.typeface
            markPaint.textAlign = Paint.Align.LEFT
            litPaint.textSize = size
            litPaint.typeface = paint.typeface
            litPaint.textAlign = Paint.Align.LEFT
            var wx = start
            var fbSurah = fbSurah0
            var fbAyah  = fbAyah0
            var fbWord  = fbWord0
            for (word in words) {
                val isMk = word.isNotEmpty() && marks.contains(word)
                val pen = when {
                    isMk -> markPaint
                    fbSurah == litSurah && fbAyah == litAyah && fbWord == litWord -> litPen
                    else -> paint
                }
                for (part in word.split(' ')) {
                    if (part.isNotEmpty()) {
                        wx = drawPart(canvas, part, wx, y, glyphs, size, pen)
                        wx -= innerSpace * size
                    }
                }
                wx += innerSpace * size
                wx -= gap
                if (!isMk) fbWord++ else { fbAyah++; fbWord = 0 }
            }
        }
    }

    // Draws text right-aligned at [right]; returns where the next text ends
    private fun drawPart(canvas: Canvas, text: String, right: Float, y: Float, glyphs: Book.Glyphs, size: Float, pen: Paint): Float {
        val w = wordWidth(text, glyphs, size)
        // A run read right to left, so a pause mark after its word lands where drawGlyphs puts it
        canvas.drawTextRun(text, 0, text.length, 0, text.length, right - w, y, true, pen)
        val spread = when (pen) {
            litPaint -> litSpread
            markPaint -> markSpread
            else -> inkSpread
        }
        if (spread > 0f) {
            val d = size * spread / zoom
            for ((dx, dy) in NUDGES) canvas.drawTextRun(text, 0, text.length, 0, text.length, right - w + dx * d, y + dy * d, true, pen)
        }
        return right - w
    }

    // Weight by dilation: redraws the glyphs nudged each way. Fake bold grows outlines and tears overlapping glyphs
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
    private fun drawRun(
        canvas: Canvas,
        face: android.graphics.fonts.Font,
        glyphIds: IntArray,
        at: FloatArray,
        count: Int,
        pen: Paint,
        spread: Float
    ) {
        canvas.drawGlyphs(glyphIds, 0, at, 0, count, face, pen)
        if (spread <= 0f) return
        /* Divided by zoom so the spread is the same in screen pixels at any zoom. */
        val d = pen.textSize * spread / zoom
        nudge(canvas, face, glyphIds, at, count, pen, d, 0f)
        nudge(canvas, face, glyphIds, at, count, pen, -d, 0f)
        nudge(canvas, face, glyphIds, at, count, pen, 0f, d)
        nudge(canvas, face, glyphIds, at, count, pen, 0f, -d)
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.S)
    private fun nudge(
        canvas: Canvas,
        face: android.graphics.fonts.Font,
        glyphIds: IntArray,
        at: FloatArray,
        count: Int,
        pen: Paint,
        dx: Float,
        dy: Float
    ) {
        canvas.withTranslation(dx, dy) { drawGlyphs(glyphIds, 0, at, 0, count, face, pen) }
    }

    /* Running head: juz on the right, surah name centred, the hizb mark or else the page on the left. */
    private fun runningHead(canvas: Canvas, left: Float, measure: Float) {
        if (pageNo <= 0) return
        if (headUp()) return upHead(canvas, left, measure)
        val pad = headBand * LABEL_TALL * LABEL_PAD
        // One size on every page: what the longest corner label and the longest surah name both fit at
        val full = label.textSize
        label.textSize = full * headFit(measure, pad)
        thicken()

        // The head band under the headroom, ending clear of the first row's marks, every label centred in it
        val depth = minOf(padBottom, padTop + headBand)
        val headTop = headroom
        val edge = resources.displayMetrics.density * frameEdge(context)
        val mid = headTop + (depth + edge) / 2f
        val y = mid - (label.ascent() + label.descent()) / 2f
        // The surah's cartouche fits within the band, clear of its rules; the juz and page ones a little lower
        val tall = minOf(headBand * LABEL_TALL, depth - 2 * HEAD_CLEAR * resources.displayMetrics.density)
        // The surah's name the size of the juz and page beside it, kept small enough that its marks clear the cartouche
        val titleSize = nameSize(label.textSize, tall)

        val ink = adornInk()
        val juzHalf = if (headJuz.isEmpty()) 0f else headFigures.width(headJuz, label) / 2f + pad
        val sideHalf = if (headSide.isEmpty()) 0f else headFigures.width(headSide, label) / 2f + pad
        val surahHalf = if (headSurah > 0) nameWidth(headSurah, titleSize) / 2f + pad else 0f
        val centre = left + measure / 2f
        border(canvas, headTop + depth, edge, ink, listOfNotNull(
            if (juzHalf > 0f) LabelGap(left + measure - 2 * juzHalf, left + measure, mid) else null,
            if (surahHalf > 0f) LabelGap(centre - surahHalf, centre + surahHalf, mid) else null,
            if (sideHalf > 0f) LabelGap(left, left + 2 * sideHalf, mid) else null
        ))

        label.textAlign = Paint.Align.CENTER
        if (headJuz.isNotEmpty()) {
            val half = juzHalf
            if (adorned) frame.label(canvas, left + measure - half, mid, half, tall * SIDE_TALL, edge, ink, cartoucheFill(context, paperColour))
            headFigures.draw(canvas, headJuz, left + measure - half, y, label)
        }

        if (headSurah > 0) {
            if (adorned) frame.label(canvas, left + measure / 2f, mid, surahHalf, tall, edge, ink, cartoucheFill(context, paperColour))
            headName(canvas, headSurah, left + measure / 2f, titleSize, mid)
        }

        if (headSide.isNotEmpty()) {
            val half = sideHalf
            if (adorned) frame.label(canvas, left + half, mid, half, tall * SIDE_TALL, edge, ink, cartoucheFill(context, paperColour))
            headFigures.draw(canvas, headSide, left + half, y, label)
        }
        label.textSize = full
    }

    /* The head in the status band: the surah in the left corner, the juz and any hizb mark as one label in the right, clear of the camera. */
    private fun upHead(canvas: Canvas, left: Float, measure: Float) {
        val d = resources.displayMetrics.density
        val full = label.textSize
        val edge = d * frameEdge(context)
        // The border's inner rule stays by the text as the band deepens; a move by hand shifts it, the text staying put
        val band = PageTune.BAND.value(context) * d
        // Never above the camera's line
        val home = upMid() + (PageFrame.BAND * d + band) / 2f
        TuneReach.raiseLeast = ceil((headroom + band - home) / d).toInt()
        val rule = maxOf(home + PageTune.RAISE.value(context) * d, headroom + band)
        // The labels on the band's middle, or moved from it by hand
        val mid = rule - band / 2f + PageTune.HEAD.value(context) * d
        val tall = upTall()
        val inset = cornerInset(mid - tall / 2f)
        val from = maxOf(left, inset)
        val to = minOf(left + measure, width - inset)
        val pad = tall * LABEL_PAD
        // One size on every page: what the longest corner label and surah name fit at, either side of the camera
        val rooms = upRooms(from, to, pad)
        var fit = upFit(rooms)
        val corner = upCorner(headJuz, if (headSide == headPage) "" else headSide)
        // A label wider than its side at that size is drawn narrower, not smaller
        label.textScaleX = if (corner.isEmpty()) 1f else minOf(1f, rooms.corner / (headFigures.width(corner, label) * fit))
        var titleSize: Float
        var surahHalf: Float
        var cornerHalf: Float
        var places: HeadPlaces
        // Shrunk once more if the two labels would still meet, as beside a corner camera
        do {
            label.textSize = full * fit
            titleSize = nameSize(label.textSize, tall)
            surahHalf = if (headSurah > 0) nameWidth(headSurah, titleSize) / 2f + pad else 0f
            cornerHalf = if (corner.isEmpty()) 0f else headFigures.width(corner, label) / 2f + pad
            places = headPlaces(from, to, surahHalf, cornerHalf, camera, pad)
            val over = places.surah + surahHalf + pad - (places.juz - cornerHalf)
            if (over <= 0f || surahHalf + cornerHalf <= 0f) break
            fit *= 1f - over / (2f * (surahHalf + cornerHalf))
        } while (true)
        thicken()
        val y = mid - (label.ascent() + label.descent()) / 2f

        val ink = adornInk()
        border(canvas, rule, edge, ink, listOfNotNull(
            if (corner.isNotEmpty()) LabelGap(places.juz - cornerHalf, places.juz + cornerHalf, mid) else null,
            if (headSurah > 0) LabelGap(places.surah - surahHalf, places.surah + surahHalf, mid) else null
        ))

        label.textAlign = Paint.Align.CENTER
        if (corner.isNotEmpty()) {
            if (adorned) frame.label(canvas, places.juz, mid, cornerHalf, tall, edge, ink, cartoucheFill(context, paperColour))
            headFigures.draw(canvas, corner, places.juz, y, label)
        }
        if (headSurah > 0) {
            if (adorned) frame.label(canvas, places.surah, mid, surahHalf, tall, edge, ink, cartoucheFill(context, paperColour))
            headName(canvas, headSurah, places.surah, titleSize, mid)
        }
        if (Settings.headGuides(context)) headGuides(canvas, rule)
        label.textSize = full
        label.textScaleX = 1f
    }

    // The ornamental border round the text, its inner top rule at [top] and the labels its head's almonds break round in [headGaps], unless the reader turned it off
    private fun border(canvas: Canvas, top: Float, edge: Float, ink: Int, headGaps: List<LabelGap>) {
        if (!adorned || !Settings.pageFrame(context)) return
        val d = resources.displayMetrics.density
        // On a phone the border fits the screen's edges; a wide screen's narrowed page keeps it to its own width
        val inset = side - padX + PageFrame.SIDE_BAND * d
        frame.frame(canvas, left = inset, top = top, right = width - inset, bottom = footTop(),
            head = PageTune.BAND.value(context) * d, foot = PageTune.FOOT_BAND.value(context) * d, size = PageFrame.BAND * d,
            side = PageFrame.SIDE_BAND * d, edge = edge, outer = OuterRule.of(context), headGaps = headGaps,
            footGaps = listOf(folioGap()), ink = ink, band = BandInk.of(context, ink, paperColour))
    }

    // The folio's cartouche, measured at the folio's own size
    private fun folioGap(): LabelGap {
        val full = label.textSize
        val narrowed = label.textScaleX
        label.textSize = PageTune.FOLIO.value(context) * resources.displayMetrics.density
        label.textScaleX = 1f
        val half = folioHalf()
        label.textSize = full
        label.textScaleX = narrowed
        return LabelGap(width / 2f - half, width / 2f + half, footMid())
    }

    private fun upCorner(juz: String, hizb: String) = listOf(juz, hizb).filter { it.isNotEmpty() }.joinToString(UP_JOIN)

    private class UpRooms(val surah: Float, val corner: Float)

    // The width a surah name and a corner label may each fill at their side of the camera
    private fun upRooms(from: Float, to: Float, pad: Float): UpRooms {
        val cam = camera
        val third = (to - from) / 3f
        // A camera in the middle splits the band; one in a corner leaves the rest to share
        if (cam != null && (cam.start + cam.endInclusive) / 2f in (from + third)..(to - third))
            return UpRooms(cam.start - from - pad * 3f, to - cam.endInclusive - pad * 3f)
        val half = (to - from - (cam?.let { it.endInclusive - it.start } ?: 0f)) / 2f - pad * 3f
        return UpRooms(half, half)
    }

    // The share of the labels' size every page's head is written at: what the longest corner label and surah name fit at,
    // or beside a wide camera a usual phone's share, as far as the longest corner label can be narrowed to it
    private fun upFit(rooms: UpRooms): Float {
        val whole = rooms.corner / (longestCorner * label.textSize)
        return minOf(1f, rooms.surah / longestName(label.textSize), maxOf(whole, minOf(HEAD_STEADY, whole / NARROWEST)))
    }

    // The widest juz and hizb label per unit of size
    private val longestCorner by lazy {
        val juz = context.getString(R.string.head_juz, figures(JUZ_MOST, resources))
        HIZB_MARKS.maxOf { headFigures.width(upCorner(juz, context.getString(it, figures(HIZB_MOST, resources))), label) } / label.textSize
    }

    // How far in from the screen's rounded corner a label must start whose top is at [top]
    private fun cornerInset(top: Float): Float {
        val r = corner
        return if (r > 0f && top < r) r - sqrt(r * r - (r - top) * (r - top)) else 0f
    }

    // Trial guides: the status band's foot, the frame's top rule and the camera's sides, in red
    private val red by lazy { Paint().apply { color = Color.RED; strokeWidth = 3f } }

    private fun headGuides(canvas: Canvas, depth: Float) {
        canvas.drawLine(0f, headroom, width.toFloat(), headroom, red)
        canvas.drawLine(0f, depth, width.toFloat(), depth, red)
        camera?.let {
            canvas.drawLine(it.start, 0f, it.start, headroom, red)
            canvas.drawLine(it.endInclusive, 0f, it.endInclusive, headroom, red)
        }
    }

    // The share of the labels' size at which the widest corner label and surah name sit side by side with a gap
    private fun headFit(measure: Float, pad: Float): Float {
        val longest = context.getString(R.string.head_hizb_three, figures(HIZB_MOST, resources))
        val label = headFigures.width(longest, label)
        val title = longestName(this.label.textSize)
        // Either side of the centre: half the title, a corner label, three paddings and a gap
        val room = measure / 2f - pad * 3f - pad * HEAD_GAP
        return (room / (label + title / 2f)).coerceAtMost(1f)
    }

    private fun adornInk(): Int = frameInk(context, markPaint.color)

    // Half the folio's cartouche, padded as the head's labels
    private fun folioHalf() = figures.width(folioText, label) / 2f + folioTall() * LABEL_PAD

    // The folio's cartouche stays inside the foot band, a small gap from its rules
    private fun folioTall() = (PageTune.FOOT_BAND.value(context) - 2 * FOOT_GAP) * resources.displayMetrics.density

    // Where the folio sits: on the middle of the border's foot, as a printed page's number; on a scrolling page below the screen
    private fun footMid() = footTop() + PageTune.FOOT_BAND.value(context) * resources.displayMetrics.density / 2f

    // The foot band's inner rule: the band ends on the page's foot, or higher when moved up by hand
    private fun footTop() = pageTall + (PageTune.DROP.value(context) - PageTune.FOOT_BAND.value(context)) * resources.displayMetrics.density

    // The labels' weight as a stroke around each letter, one width for every label whatever its size
    private fun thicken() {
        label.strokeWidth = PageTune.LABELS.value(context) * resources.displayMetrics.density * labelSpread * 2f
    }

    // --- the running head's surah name: the mushaf's own title glyph, as the page writes it ---

    // Matched to the corner labels' size, kept within the cartouche's height
    private fun nameSize(labelSize: Float, tall: Float) = minOf(labelSize * NAME_MATCH, tall * LABEL_CLEAR / Titles.TALL) * PageTune.NAME.value(context)

    private fun nameWidth(surah: Int, size: Float) = Mushaf.titlesApart.width(context, surah) * size

    // The widest surah title per unit of size, for the head's fitting
    private val longestPerSize by lazy { (1..Mushaf.SURAHS).maxOf { Mushaf.titlesApart.width(context, it) } }

    private fun longestName(labelSize: Float) = longestPerSize * labelSize * NAME_MATCH * PageTune.NAME.value(context)

    private fun headName(canvas: Canvas, surah: Int, centre: Float, size: Float, mid: Float) =
        title(canvas, Mushaf.titlesApart, surah, centre, size, mid + Titles.RISE * size)

    /* The surah's printed title, one glyph of [from], about [centre] on the baseline [y]. */
    private fun title(canvas: Canvas, from: Titles, surah: Int, centre: Float, size: Float, y: Float) {
        val cp = Titles.code(surah)
        val id = from.glyphs(context)?.id(cp) ?: return
        if (id < 0) return
        val x = centre - from.width(context, surah) * size / 2f
        titlePaint.textSize = size
        val face = from.face(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && face != null) {
            oneId[0] = id
            oneSpot[0] = x
            oneSpot[1] = y
            canvas.drawGlyphs(oneId, 0, oneSpot, 0, 1, face, titlePaint)
        } else {
            titlePaint.typeface = from.typeface(context)
            titlePaint.textAlign = Paint.Align.LEFT
            canvas.drawText(String(Character.toChars(cp)), x, y, titlePaint)
        }
    }

    /* The surah's own Basmalah, drawn from the face it lives in. */
    private fun basmalah(canvas: Canvas, words: List<String>, centre: Float, size: Float, y: Float) {
        if (words.isEmpty()) return
        val from = book.basmalahPage
        val glyphs = book.glyphs(context, from) ?: return

        val scale = size / glyphs.upem
        var total = 0f
        for (word in words) total += wordWidth(word, glyphs, size)
        if (total <= 0f) return

        titlePaint.textSize = size

        var pen = centre + total / 2f
        var n = 0
        for (word in words) {
            var i = 0
            while (i < word.length) {
                val cp = word.codePointAt(i)
                i += Character.charCount(cp)
                val id = glyphs.id(cp)
                if (id < 0) {
                    pen -= innerSpace * size
                    continue
                }
                val advance = glyphs.advance(cp) * scale
                if (n * 2 + 1 >= spots.size) grow()
                ids[n] = id
                spots[n * 2] = pen - advance
                spots[n * 2 + 1] = y
                n++
                pen -= advance
            }
        }
        if (n == 0) return

        val face = book.font(context, from)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && face != null) {
            canvas.drawGlyphs(ids, 0, spots, 0, n, face, titlePaint)
        } else {
            titlePaint.typeface = book.face(context, from)
            titlePaint.textAlign = Paint.Align.LEFT
            var wx = centre + total / 2f
            for (word in words) {
                val w = wordWidth(word, glyphs, size)
                canvas.drawText(word, wx - w, y, titlePaint)
                wx -= w
            }
        }
    }

    private fun folio(canvas: Canvas) {
        if (pageNo > 0) folioAt(canvas, footMid())
    }

    private fun folioAt(canvas: Canvas, mid: Float) {
        val full = label.textSize
        label.textSize = PageTune.FOLIO.value(context) * resources.displayMetrics.density
        thicken()
        label.textAlign = Paint.Align.CENTER
        if (adorned) {
            // On the border's foot, as the printed page's number sits on its frame
            val edge = resources.displayMetrics.density * frameEdge(context)
            frame.label(canvas, width / 2f, mid, folioHalf(), folioTall(), edge, adornInk(), cartoucheFill(context, paperColour))
        }
        figures.draw(canvas, folioText, width / 2f, mid - (label.ascent() + label.descent()) / 2f, label)
        label.textSize = full
    }

    private fun lineWidth(words: List<String>, glyphs: Book.Glyphs, size: Float): Float {
        var sum = 0f
        for (word in words) sum += wordWidth(word, glyphs, size)
        return sum
    }

    private fun wordWidth(word: String, glyphs: Book.Glyphs, size: Float): Float {
        val scale = size / glyphs.upem
        var sum = 0f
        var i = 0
        while (i < word.length) {
            val cp = word.codePointAt(i)
            i += Character.charCount(cp)
            sum += if (glyphs.id(cp) < 0) innerSpace * size else glyphs.advance(cp) * scale
        }
        return sum
    }

    private fun grow() {
        ids = ids.copyOf(ids.size * 2)
        spots = spots.copyOf(spots.size * 2)
    }

    private fun growMarks() {
        markIds = markIds.copyOf(markIds.size * 2)
        markSpots = markSpots.copyOf(markSpots.size * 2)
    }

    private fun growLit() {
        litIds = litIds.copyOf(litIds.size * 2)
        litSpots = litSpots.copyOf(litSpots.size * 2)
    }

    companion object {
        /** The page whose first line stands in as the style preview: An-Nahl, 273. */
        private const val FLASH_HOLD_MS = 2200L
        private const val FLASH_FADE_MS = 800L
        private const val FLASH_ALPHA = 0x55
        const val PREVIEW_PAGE = 273
        private const val PREVIEW_LOW = 0.68f
        // How far the preview's frame stands in from its card, clear of the rounded corners, in dp
        private const val PREVIEW_INSET = 10f

        /** Lines to a mushaf page. */
        const val GRID = 15

        // Type-to-row ratio past which a page scrolls: portrait phones are 0.44-0.56, landscape about 2.6
        const val TALL_FROM = 0.6f

        // Row proportion for scrolling pages: a portrait phone's, so landscape keeps the same line spacing
        const val READING_ROW = 0.45f

        /** How long bringing a lit word into view takes, in ms: quick enough to keep up with recitation. */
        const val REVEAL_MS = 280

        /** How far each bold pass is offset, as a fraction of the type size. */
        const val BOLD_SPREAD = 0.018f

        /** The spread for each weight, indexed by Settings.WEIGHT_*: regular, light, medium, bold. */
        private val WEIGHTS = floatArrayOf(0f, 0.006f, 0.011f, BOLD_SPREAD)

        /* A weight as a dilation spread; anything unknown draws regular. */
        // The four ways a glyph is nudged to thicken it
        private val NUDGES = listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)

        private fun spread(weight: Int) = WEIGHTS.getOrElse(weight) { 0f }

        // A surah's band, as a share of its line's height
        private const val BAND_TALL = 0.86f

        // The frame: its rules' thickness in dp, and its label cartouches' height in the head band and padding either side of their words
        private const val LABEL_TALL = 1.1f
        // Of a label cartouche's height, what a title may fill
        private const val LABEL_CLEAR = 0.94f
        private const val LABEL_PAD = 0.28f
        // The juz and page cartouches stand lower than the surah's, which must hold its marks
        private const val SIDE_TALL = 0.82f
        // The surah's cartouche's clearance from the head band's rules, in dp
        private const val HEAD_CLEAR = 2.5f
        // How far the ornament's colour is drawn toward the page by night
        // The box behind a lit word that keeps its colours: its alpha out of 255, and its corners as a share of a line
        private const val LIT_BOX_ALPHA = 0x5C
        private const val LIT_ROUND = 0.12f
        // The folio cartouche's gap inside the foot band, in dp
        private const val FOOT_GAP = 3f
        // The head's numbers against its words
        private const val HEAD_DIGITS = 1.25f
        // The head's surah name against the corner labels' size
        private const val NAME_MATCH = 1.6f
        // The share of the labels' size a usual phone's head is written at, and how far a long label may be narrowed to keep it
        private const val HEAD_STEADY = 0.8f
        private const val NARROWEST = 0.75f
        // The least gap between neighbouring cartouches, in paddings, and the highest hizb
        private const val HEAD_GAP = 0.5f
        private const val HIZB_MOST = 60
        private const val JUZ_MOST = 30

        /** Furthest the page may be pinched. Past 3x the glyphs gain nothing. */
        const val MAX_ZOOM = 3f

        // Letting go of a pinch in below this zoom returns to the whole page
        const val SNAP_BACK_ZOOM = 1.4f
        // Below this any pinch ends at the whole page
        const val SNAP_EXACT = 1.05f
        const val SETTLE_MS = 200L

        // On-screen type size where glyph seams start to show
        const val SEAM_FROM_PX = 76f

        /** Zoom past which the seam guard comes on whatever the type's size — the original rule, kept for small screens. */
        const val SEAM_ZOOM = 1.2f

        /** Outward stroke that closes that seam, in screen pixels. */
        const val SEAM_STROKE = 0.35f

        // --- layout tuning (dp) ---

        /** Gap between the left/right edge and the text grid. */
        const val PAD_X = 14f

        /** Gap above the header band. */
        const val PAD_TOP = 8f

        /** Gap below the footer band, between footer and screen bottom. */
        const val PAD_BOTTOM = 32f

        /** Height of the header band (holds juz + surah name + page number). */
        const val HEAD_BAND = 30f

        /** The least status band (dp) the head moves up into, and the gap then left between the frame's rule and the text. */
        const val HEAD_UP_MIN = 22f
        const val UP_CLEAR = 6f
        // In the status band: the cartouches' share of the band's usual height, and what joins the juz and hizb
        private const val UP_TALL = 0.9f
        private const val UP_JOIN = "   "

        /** The hizb, a quarter, half and three-quarters into it, as the header names them. */
        private val HIZB_MARKS = intArrayOf(
            R.string.head_hizb, R.string.head_hizb_quarter, R.string.head_hizb_half, R.string.head_hizb_three
        )

        /** Smallest type size (dp) a page may be narrowed to so it fits whole; below it the page scrolls. */
        const val MIN_FIT_BODY = 20f
    }
}
