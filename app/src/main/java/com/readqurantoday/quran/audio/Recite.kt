package com.readqurantoday.quran.audio

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.readqurantoday.quran.data.Ayat
import com.readqurantoday.quran.data.Mushaf
import com.readqurantoday.quran.data.Surahs
import com.readqurantoday.quran.settings.Settings
import com.readqurantoday.quran.stats.ListenClock
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/** One ExoPlayer for the whole app; outlives any individual screen. */
object Recite {

    private const val BUCKET = "https://audio.readqurantoday.com"

    data class Reciter(val id: String, val name: String, val nameAr: String, val note: String, val noteAr: String) {

        /** The name in the script the interface is read in. */
        fun called(context: Context) = if (arabicScript(context)) nameAr else name

        /** What tells this recording from another by the same reciter; empty for most. */
        fun note(context: Context) = if (noteAr.isEmpty() || arabicScript(context)) noteAr else note

        private fun arabicScript(context: Context) = Settings.language(context) in setOf("ar", "fa", "ur")
    }

    private val all = ArrayList<Reciter>()
    private var fallback = ""

    private var player: ExoPlayer? = null

    @SuppressLint("StaticFieldLeak") // applicationContext only — no Activity reference
    private var app: Context? = null

    /* Where we seeked to, until currentPosition has caught up (avoids a flicker). */
    private var wanted = -1

    /* ExoPlayer reports rendered audio position, so no pipeline-delay correction needed. */
    private const val BEHIND = 0

    var playing = 0
        private set

    var onChange: (() -> Unit)? = null

    // Order matters: the repeat sheet maps choices to modes by position
    const val ONCE = 0
    const val AYAH = 1
    const val PAGE = 2
    const val SURAH = 3

    var repeat = ONCE

    // Where page repeat returns to if the audio ends mid-loop, in ms
    var loopFrom = 0

    fun at(): Int {
        val p = player ?: return if (wanted >= 0) wanted else 0

        val now = try {
            p.currentPosition.toInt()
        } catch (_: Exception) {
            0
        }

        if (wanted >= 0) {
            /* Seek lands on a frame; within 500ms counts as arrived. */
            if (kotlin.math.abs(now - wanted) < 500) {
                wanted = -1
                return if (isPlaying()) now + BEHIND else now
            }
            return wanted
        }
        return if (isPlaying()) now + BEHIND else now
    }

    fun seek(ms: Int) {
        wanted = ms.coerceAtLeast(0)
        player?.seekTo(wanted.toLong())
        PlayerService.refresh()
    }

    // The screen and the system media controls both follow every change
    private fun changed() {
        onChange?.invoke()
        PlayerService.refresh()
    }

    /** Length of the loaded surah in ms, or 0 while unknown. */
    fun length(): Int = player?.duration?.takeIf { it > 0 }?.toInt() ?: 0

    fun play() {
        if (!wantsToPlay()) toggle()
    }

    fun pause() {
        if (wantsToPlay()) toggle()
    }

    /** Jump to the next ayah, or back to the start of this one (the previous one if just begun). */
    fun skipAyah(forward: Boolean) {
        val where = app ?: return
        val voice = chosen(where) ?: return
        val timing = Timing.of(where, playing, voice.id) ?: return
        val at = at()
        val now = timing.ayahAt(at)
        if (forward && now >= timing.count) {
            if (playing < Mushaf.SURAHS) start(where, playing + 1, 0, wantsToPlay())
            return
        }
        val target = when {
            forward -> now + 1
            at - timing.startOf(now) > RESTART_WITHIN -> now
            else -> now - 1
        }.coerceIn(1, timing.count)
        seek(timing.startOf(target))
        changed()
    }

    // Past this far into an ayah, "previous" restarts it rather than going back one
    private const val RESTART_WITHIN = 2000

    fun load(context: Context) {
        if (all.isNotEmpty()) return
        val text = context.assets.open("data/recitations.json").use { it.readBytes() }
        val root = JSONObject(String(text, Charsets.UTF_8))
        fallback = root.optString("default")

        val list = root.optJSONArray("recitations") ?: return
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i)
            all.add(
                Reciter(
                    id = o.getString("id"),
                    name = o.optString("name"),
                    nameAr = o.optString("nameAr"),
                    note = o.optString("note"),
                    noteAr = o.optString("noteAr")
                )
            )
        }
    }

    fun reciters(): List<Reciter> = all

    fun chosen(context: Context): Reciter? {
        val id = Settings.reciter(context) ?: fallback
        return all.firstOrNull { it.id == id } ?: all.firstOrNull()
    }

    fun choose(context: Context, id: String) {
        Settings.setReciter(context, id)
    }

    /* Returns true while buffering too, unlike isPlaying() which is false until audio flows. */
    fun wantsToPlay() = playing != 0 && (player?.playWhenReady == true)

    // Asked for every surah at once by the downloads screen, so each is worked out once
    private val urls = ConcurrentHashMap<String, String>()

    // The timing files name their audio in their first fields, well inside this much
    private const val HEAD_BYTES = 1024
    private val audioPath = Regex(""""audioPath"\s*:\s*"([^"]*)"""")

    /** Resolve the audio URL from the timing file, falling back to a default path. */
    fun urlFor(context: Context, surah: Int, reciter: String): String = urls.getOrPut("$reciter/$surah") {
        val padded = surah.toString().padStart(3, '0')
        val path = try {
            val head = ByteArray(HEAD_BYTES)
            val read = context.assets.open("surah/$surah/$padded.$reciter.timing.json").use { it.read(head) }
            audioPath.find(String(head, 0, read.coerceAtLeast(0), Charsets.UTF_8))?.groupValues?.get(1).orEmpty()
        } catch (_: Exception) {
            ""
        }
        "$BUCKET/${path.ifEmpty { "$reciter/$padded.mp3" }}"
    }

    /** The last recitation stopped because its audio could not be played; cleared by the next start. */
    var failed = false
        private set

    // Pauses for a call, another app's sound or headphones pulled out, and keeps streaming with the screen off
    private fun newPlayer(app: Context) = ExoPlayer.Builder(app)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
            /* handleAudioFocus = */ true
        )
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .build()

    fun start(context: Context, surah: Int, from: Int = 0, andPlay: Boolean = true) {
        if (surah <= 0) return
        val voice = chosen(context) ?: return
        stop()
        failed = false

        app = context.applicationContext
        playing = surah
        if (from > 0) wanted = from

        val uri = if (Downloads.has(context.applicationContext, surah, voice.id))
            Uri.fromFile(Downloads.file(context, surah, voice.id))
        else urlFor(context.applicationContext, surah, voice.id).toUri()

        player = newPlayer(context.applicationContext).apply {
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED) {
                        // A page that ends the surah loops here too: the audio ends before the controller's check
                        if (repeat == SURAH || repeat == PAGE) {
                            val back = if (repeat == PAGE) loopFrom else 0
                            seekTo(back.toLong())
                            play()
                            wanted = back
                            changed()
                            return
                        }
                        val next = playing + 1
                        val where = app
                        if (next in 2..Mushaf.SURAHS && where != null) {
                            start(where, next, 0, true)
                        } else {
                            stop()
                        }
                        return
                    }
                    changed()
                }

                override fun onPlayerError(error: PlaybackException) {
                    // Set first: the screen asks for it as it hears of the stop
                    failed = true
                    stop()
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    app?.let {
                        ListenClock.heard(it, playing, isPlaying)
                        PlayerService.show(it, playing)
                    }
                    changed()
                }
            })

            setMediaItem(MediaItem.fromUri(uri))
            setPlaybackSpeed(Settings.speed(context))

            /* Seek before prepare so ExoPlayer starts at the right position. */
            if (from > 0) seekTo(from.toLong())
            prepare()
            if (andPlay) play()
        }
        app?.let { PlayerService.show(it, surah) }
        changed()
    }

    // Positions stay in recording time, so word timings hold at any speed
    fun setSpeed(speed: Float) {
        player?.setPlaybackSpeed(speed)
    }

    fun toggle() {
        val p = player ?: return
        /* Check playWhenReady, not isPlaying — isPlaying is false while buffering. */
        if (wantsToPlay()) p.pause() else p.play()
        changed()
    }

    fun isPlaying() = player?.isPlaying == true

    /** The ayah of [playing] the recitation is on, or 0 when nothing is playing. */
    fun playingAyah(context: Context): Int {
        val surah = playing
        if (surah == 0) return 0
        val timing = chosen(context)?.id?.let { Timing.of(context, surah, it) }
        return timing?.ayahAt(at())?.coerceAtLeast(1) ?: 1
    }

    /** The mushaf page the recitation is on, or 0 when nothing is playing. */
    fun playingPage(context: Context): Int {
        val surah = playing
        if (surah == 0) return 0
        val page = if (Ayat.ready) Ayat.pageOf(surah, playingAyah(context)) else 0
        return if (page > 0) page else Surahs.of(surah)?.from ?: 0
    }

    /** Recite [surah] from [ayah]: an ayah is a stretch of its surah's recording. */
    fun startAyah(context: Context, surah: Int, ayah: Int) {
        val from = chosen(context)?.id?.let { Timing.of(context, surah, it)?.startOf(ayah) } ?: 0
        start(context, surah, from)
    }

    /** Recite from the first ayah that begins on [page]. */
    fun startPage(context: Context, page: Int) {
        val surah = if (Ayat.ready) Ayat.surahAt(page) else Surahs.ofPage(page)?.id ?: 0
        if (surah <= 0) return
        startAyah(context, surah, if (Ayat.ready) Ayat.ayahAt(page).coerceAtLeast(1) else 1)
    }

    // Play pressed but no sound yet; shows the spinner. Held back by a call is not loading
    fun waiting() = wantsToPlay() && !isPlaying() &&
        player?.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE

    fun stop() {
        val ctx = app
        val p = player
        ctx?.let { ListenClock.heard(it, 0, false) }
        player = null
        playing = 0
        wanted = -1
        p?.release()
        ctx?.let { PlayerService.dismiss(it) }
        changed()
    }
}
