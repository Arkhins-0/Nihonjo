package com.arkhins.nihonjo.core.speech

import javazoom.jl.player.Player
import com.arkhins.nihonjo.core.listening.ClipLocation
import com.arkhins.nihonjo.core.listening.ClipPlayer
import com.arkhins.nihonjo.core.logger.Logger
import java.io.ByteArrayInputStream
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Plays a recording on desktop. Java has no MP3 decoder of its own, so JLayer decodes it. It
 * plays at one speed only: a slow replay sounds like the usual one here.
 */
class JvmClipPlayer : ClipPlayer {

    private class Playing(val player: Player, val onDone: () -> Unit) {
        private val ended = AtomicBoolean(false)

        fun end() {
            if (ended.compareAndSet(false, true)) onDone()
        }
    }

    @Volatile
    private var playing: Playing? = null

    override fun play(clip: ClipLocation, rate: Float, onDone: () -> Unit) {
        stop()
        val current = try {
            val bytes = RandomAccessFile(clip.path, "r").use { file ->
                file.seek(clip.offset)
                ByteArray(clip.length.toInt()).also(file::readFully)
            }
            Playing(Player(ByteArrayInputStream(bytes)), onDone)
        } catch (error: Exception) {
            Logger.d("recording not played: ${error.message}")
            onDone()
            return
        }
        playing = current
        thread(isDaemon = true, name = "listening-recording") {
            try {
                current.player.play()
            } catch (error: Exception) {
                Logger.d("recording stopped: ${error.message}")
            } finally {
                runCatching { current.player.close() }
                if (playing === current) playing = null
                current.end()
            }
        }
    }

    override fun stop() {
        val current = playing ?: return
        playing = null
        // Closing the player ends play() on its thread.
        runCatching { current.player.close() }
        current.end()
    }

}
