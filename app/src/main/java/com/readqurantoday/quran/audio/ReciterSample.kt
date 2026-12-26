package com.readqurantoday.quran.audio

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/** Al-Fatihah in a reciter's voice, heard while choosing one; apart from Recite so a surah keeps its place. */
class ReciterSample(private val context: Context, private val changed: () -> Unit, private val failed: () -> Unit) {

    private var player: ExoPlayer? = null
    private var paused = false

    /** The reciter being heard, or null. */
    var playing: String? = null
        private set

    val loading get() = playing != null && player?.isPlaying != true

    /** Plays [reciter], in place of any other; a second tap stops it. */
    fun toggle(reciter: String) {
        val again = reciter == playing
        silence()
        if (!again) {
            // The recitation waits, and carries on when the choosing is over
            if (Recite.wantsToPlay()) { Recite.pause(); paused = true }
            playing = reciter
            player = ExoPlayer.Builder(context.applicationContext).build().apply {
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) = changed()
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_ENDED) { silence(); changed() }
                    }
                    override fun onPlayerError(error: PlaybackException) { silence(); changed(); failed() }
                })
                val kept = Downloads.has(context, SURAH, reciter)
                setMediaItem(MediaItem.fromUri(
                    if (kept) Uri.fromFile(Downloads.file(context, SURAH, reciter)) else Recite.urlFor(context, SURAH, reciter).toUri()
                ))
                prepare()
                play()
            }
        }
        changed()
    }

    /** The choosing is over: silent, and the recitation it paused carries on. */
    fun end() {
        silence()
        if (paused) { paused = false; Recite.play() }
    }

    private fun silence() {
        val was = player
        player = null
        playing = null
        was?.release()
    }

    private companion object {
        const val SURAH = 1
    }
}
