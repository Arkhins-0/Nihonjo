package com.arkhins.nihonjo.core.speech

import android.media.AudioAttributes
import android.media.MediaPlayer
import com.arkhins.nihonjo.core.listening.ClipLocation
import com.arkhins.nihonjo.core.listening.ClipPlayer
import com.arkhins.nihonjo.core.logger.Logger
import java.io.FileInputStream

/** Plays a recording straight out of its pack file, slowed down where a slow replay is asked for. */
class AndroidClipPlayer : ClipPlayer {

    private var player: MediaPlayer? = null
    private var onDone: (() -> Unit)? = null

    override fun play(clip: ClipLocation, rate: Float, onDone: () -> Unit) {
        stop()
        val media = MediaPlayer()
        player = media
        this.onDone = onDone
        try {
            media.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            FileInputStream(clip.path).use { media.setDataSource(it.fd, clip.offset, clip.length) }
            media.setOnCompletionListener { finish(it) }
            media.setOnErrorListener { failed, _, _ ->
                finish(failed)
                true
            }
            media.prepare()
            // Setting a speed also starts a prepared player, so it comes just before start().
            if (rate != 1f) media.playbackParams = media.playbackParams.setSpeed(rate)
            media.start()
        } catch (error: Exception) {
            Logger.d("recording not played: ${error.message}")
            finish(media)
        }
    }

    override fun stop() {
        val media = player ?: return
        runCatching { if (media.isPlaying) media.stop() }
        finish(media)
    }

    /** Lets go of [media] and reports the end, unless a newer recording has taken its place. */
    private fun finish(media: MediaPlayer) {
        if (media !== player) return
        player = null
        media.release()
        val done = onDone
        onDone = null
        done?.invoke()
    }

}
