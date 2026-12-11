package nl.nielsnotsmurf.cleanui.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import java.util.concurrent.Executors

private val executor = Executors.newSingleThreadExecutor()
private val tracks = HashMap<Sfx, AudioTrack>()

private val handler by lazy { Handler(Looper.getMainLooper()) }
private var pending: Runnable? = null
private var wakeLock: PowerManager.WakeLock? = null

/** Set when the store is created, so a queued beep can hold the CPU awake. */
@Volatile internal var soundContext: Context? = null

private fun releaseWake() {
    wakeLock?.let { if (it.isHeld) runCatching { it.release() } }
    wakeLock = null
}

// A Handler's clock (uptime) stops while the CPU sleeps with the screen off, so on its own the beep
// only sounded once the phone woke up again. A partial wake lock held until the beep keeps the CPU
// running, so the beep sounds at the real end of the rest, also over other apps.
internal actual fun schedulePcm(sfx: Sfx, delayMs: Long, render: () -> ShortArray) {
    cancelScheduledPcm()
    val delay = delayMs.coerceAtLeast(0L)
    runCatching {
        val pm = soundContext?.getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "vitruvian:restBeep")?.also {
            it.setReferenceCounted(false)
            it.acquire(delay + 5_000L)
        }
    }
    // Build the sound ahead of time so the beep itself has no start-up delay.
    executor.execute { runCatching { tracks.getOrPut(sfx) { build(render()) } } }
    val r = Runnable { pending = null; playPcm(sfx, render); val held = wakeLock; handler.postDelayed({ if (wakeLock === held) releaseWake() }, 5_000L) }
    pending = r
    handler.postDelayed(r, delay)
}

internal actual fun cancelScheduledPcm() {
    pending?.let { handler.removeCallbacks(it) }
    pending = null
    releaseWake()
}

/**
 * Each sound lives in a static [AudioTrack], built on first use. If playing fails (the track died, for
 * example after an audio-route change), it is rebuilt once, so a beep is not lost.
 */
internal actual fun playPcm(sfx: Sfx, render: () -> ShortArray) {
    executor.execute {
        for (attempt in 0..1) {
            val ok = runCatching {
                val track = tracks.getOrPut(sfx) { build(render()) }
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                track.reloadStaticData()
                track.setVolume(1f)
                track.play()
            }.isSuccess
            if (ok) break
            tracks.remove(sfx)?.let { runCatching { it.release() } }
        }
    }
}

// The synthesised beeps are quiet next to recorded sounds (Phoenix); Android amplifies them here.
private const val GAIN = 1.7f

private fun build(pcm: ShortArray): AudioTrack {
    val track = AudioTrack.Builder()
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .setAudioFormat(
            AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(CleanSounds.RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
        )
        .setTransferMode(AudioTrack.MODE_STATIC)
        .setBufferSizeInBytes(pcm.size * 2)
        .build()
    val loud = ShortArray(pcm.size) { (pcm[it] * GAIN).toInt().coerceIn(-32768, 32767).toShort() }
    track.write(loud, 0, loud.size)
    return track
}
