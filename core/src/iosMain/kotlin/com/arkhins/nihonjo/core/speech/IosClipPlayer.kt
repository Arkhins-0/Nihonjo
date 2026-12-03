package com.arkhins.nihonjo.core.speech

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioPlayerDelegateProtocol
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSFileHandle
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.closeFile
import platform.Foundation.fileHandleForReadingAtPath
import platform.Foundation.readDataOfLength
import platform.Foundation.seekToFileOffset
import platform.darwin.NSObject
import com.arkhins.nihonjo.core.getPrivateAppDataDirPath
import com.arkhins.nihonjo.core.listening.ClipLocation
import com.arkhins.nihonjo.core.listening.ClipPlayer

/** The folder of the recorded packs: inside the app's own data, and kept out of iCloud backups. */
@OptIn(ExperimentalForeignApi::class)
fun recordingsFolderPath(): String {
    val path = getPrivateAppDataDirPath() + "/listening"
    NSFileManager.defaultManager.createDirectoryAtPath(path, withIntermediateDirectories = true, attributes = null, error = null)
    NSURL.fileURLWithPath(path).setResourceValue(true, forKey = NSURLIsExcludedFromBackupKey, error = null)
    return path
}

/** Plays a recording read out of its pack file, slowed down where a slow replay is asked for. */
@OptIn(ExperimentalForeignApi::class)
class IosClipPlayer : ClipPlayer {

    private var player: AVAudioPlayer? = null
    private var onDone: (() -> Unit)? = null
    private var sessionReady = false

    private val delegate = object : NSObject(), AVAudioPlayerDelegateProtocol {
        override fun audioPlayerDidFinishPlaying(player: AVAudioPlayer, successfully: Boolean) = finish(player)
        override fun audioPlayerDecodeErrorDidOccur(player: AVAudioPlayer, error: NSError?) = finish(player)
    }

    override fun play(clip: ClipLocation, rate: Float, onDone: () -> Unit) {
        stop()
        val audio = read(clip)?.let { AVAudioPlayer(data = it, error = null) }
        if (audio == null) {
            onDone()
            return
        }
        if (!sessionReady) {
            // Playback, so the recording is heard with the ring switch on silent.
            AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, error = null)
            sessionReady = true
        }
        player = audio
        this.onDone = onDone
        audio.delegate = delegate
        audio.enableRate = true
        audio.rate = rate
        audio.prepareToPlay()
        if (!audio.play()) finish(audio)
    }

    override fun stop() {
        val audio = player ?: return
        audio.stop()
        finish(audio)
    }

    private fun read(clip: ClipLocation): NSData? {
        val handle = NSFileHandle.fileHandleForReadingAtPath(clip.path) ?: return null
        handle.seekToFileOffset(clip.offset.toULong())
        val data = handle.readDataOfLength(clip.length.toULong())
        handle.closeFile()
        return data.takeIf { it.length.toLong() == clip.length }
    }

    /** Reports the end, unless a newer recording has taken [audio]'s place. */
    private fun finish(audio: AVAudioPlayer) {
        if (audio !== player) return
        player = null
        val done = onDone
        onDone = null
        done?.invoke()
    }

}
