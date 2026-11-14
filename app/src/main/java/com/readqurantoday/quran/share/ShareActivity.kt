package com.readqurantoday.quran.share

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.widget.TextView
import androidx.core.content.FileProvider
import com.readqurantoday.quran.R
import com.readqurantoday.quran.data.AyahText
import com.readqurantoday.quran.data.Ayat
import com.readqurantoday.quran.data.Surahs
import com.readqurantoday.quran.offMain
import com.readqurantoday.quran.settings.Settings
import com.readqurantoday.quran.ui.CardsActivity
import com.readqurantoday.quran.ui.actionRow
import com.readqurantoday.quran.ui.card
import com.readqurantoday.quran.ui.notice
import com.readqurantoday.quran.ui.pickRow
import com.readqurantoday.quran.ui.pickSurah
import com.readqurantoday.quran.ui.stepperRow
import com.readqurantoday.quran.video.VideoActivity
import java.io.File

/** Ayahs to share: a surah and its ayahs from and to, as text to copy or send, as a picture, or as a recitation video. */
class ShareActivity : CardsActivity(R.string.share_title) {

    private lateinit var range: AyahRange
    // False until the pointed text is read; the preview and the text actions wait for it
    private var textReady = false
    private var drawing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Surahs.load(this)
        range = savedInstanceState?.let { rangeOf(it.getInt(SURAH), it.getInt(FROM), it.getInt(TO)) }
            ?: rangeOf(intent.getIntExtra(SURAH, 0), intent.getIntExtra(FROM, 0), intent.getIntExtra(TO, 0))
        build()
        sayBars()
        offMain({ AyahText.load(applicationContext) }) { read ->
            textReady = read
            if (!isDestroyed) build()
        }
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt(SURAH, range.surah.id)
        out.putInt(FROM, range.from)
        out.putInt(TO, range.to)
    }

    // The ayahs asked for; with none, the first ayah of the page last read
    private fun rangeOf(surah: Int, from: Int, to: Int): AyahRange {
        val last = Settings.lastPage(this)
        val asked = Surahs.of(surah)
        val s = asked ?: Surahs.of(Ayat.surahAt(last)) ?: Surahs.ofPage(last) ?: Surahs.list().first()
        val opens = if (asked != null) from else if (s.id == Ayat.surahAt(last)) Ayat.ayahAt(last) else 1
        val first = opens.coerceIn(1, s.ayahs)
        return AyahRange(s, first, to.coerceIn(first, s.ayahs))
    }

    private fun build() {
        cards.removeAllViews()
        val ayahs = range.surah.ayahs
        layoutInflater.card(cards, 0, listOf(
            layoutInflater.pickRow(cards, R.string.video_surah, range.surah.name) {
                pickSurah(getString(R.string.video_surah), range.surah.id) { id, ayah ->
                    val s = checkNotNull(Surahs.of(id))
                    // An ayah found by its words is the one to share
                    val from = ayah ?: 1
                    range = AyahRange(s, from, from)
                    build()
                }
            },
            stepperRow(cards, R.string.video_from, range.from, 1..ayahs) {
                range = range.copy(from = it, to = range.to.coerceAtLeast(it))
                build()
            },
            stepperRow(cards, R.string.video_to, range.to, range.from..ayahs) {
                range = range.copy(to = it)
                build()
            }
        ))

        range.ayahs()?.let { said ->
            layoutInflater.card(cards, range.reference(this), listOf(
                (layoutInflater.inflate(R.layout.row_share_text, cards, false) as TextView).apply { text = said }
            ))
        }

        layoutInflater.card(cards, R.string.share_as, listOfNotNull(
            layoutInflater.actionRow(cards, R.string.share_copy) { copy() }.takeIf { textReady },
            layoutInflater.actionRow(cards, R.string.share_text) { sendText() }.takeIf { textReady },
            layoutInflater.actionRow(cards, R.string.share_picture) { sendPicture() },
            layoutInflater.actionRow(cards, R.string.video_title) { makeVideo() }
        ))
    }

    private fun copy() {
        val text = range.text(this) ?: return
        val board = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        board.setPrimaryClip(ClipData.newPlainText(range.reference(this), text))
        // From Android 13 the phone itself shows what was copied
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) notice(getString(R.string.share_copied))
    }

    private fun sendText() {
        val text = range.text(this) ?: return
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(send, getString(R.string.share_title)))
    }

    // Drawn and written off the main thread; a second tap meanwhile is not a second picture
    private fun sendPicture() {
        if (drawing) return
        drawing = true
        val asked = range
        offMain({
            val drawn = AyahPicture(this).draw(asked)
            drawn.failed to drawn.bitmap?.let { kept(it) }
        }) { (failed, file) ->
            drawing = false
            if (isDestroyed) return@offMain
            when {
                failed == AyahPicture.Failed.TOO_LONG -> notice(getString(R.string.share_too_long))
                file == null -> notice(getString(R.string.share_failed))
                else -> {
                    val uri = FileProvider.getUriForFile(this, "$packageName.share", file)
                    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                        .putExtra(Intent.EXTRA_TEXT, "${asked.reference(this)}\n${asked.link}")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    startActivity(Intent.createChooser(send, getString(R.string.share_title)))
                }
            }
        }
    }

    // One picture kept at a time, in the cache, where the phone may clear it
    private fun kept(picture: Bitmap): File? = try {
        val file = File(File(cacheDir, FOLDER).apply { mkdirs() }, PICTURE)
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        file
    } catch (_: Exception) {
        null
    }

    private fun makeVideo() = startActivity(
        Intent(this, VideoActivity::class.java)
            .putExtra(VideoActivity.SURAH, range.surah.id)
            .putExtra(VideoActivity.FROM, range.from)
            .putExtra(VideoActivity.TO, range.to)
    )

    companion object {
        private const val SURAH = "surah"
        private const val FROM = "from"
        private const val TO = "to"
        private const val FOLDER = "share"
        private const val PICTURE = "ayahs.png"

        /** Opens on ayah [ayah] of [surah], ready to widen to a run of ayahs. */
        fun intent(context: Context, surah: Int, ayah: Int): Intent =
            Intent(context, ShareActivity::class.java).putExtra(SURAH, surah).putExtra(FROM, ayah).putExtra(TO, ayah)
    }
}
