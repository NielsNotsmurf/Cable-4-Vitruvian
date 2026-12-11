package nl.nielsnotsmurf.cleanui.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import java.util.concurrent.Executors

private val executor = Executors.newSingleThreadExecutor()
private val tracks = HashMap<Sfx, AudioTrack>()

private val handler by lazy { Handler(Looper.getMainLooper()) }
private var pending: Runnable? = null
private var wakeLock: PowerManager.WakeLock? = null
private var pendingTone: Runnable? = null

// A second, simple route next to the AudioTrack: the system ToneGenerator on the media stream
// (80%, as in Phoenix). It makes the important beeps (set done, rest over) audible even if the
// AudioTrack route fails or is too quiet. Created on first use, always on the executor thread.
private var toneGenerator: ToneGenerator? = null

private fun tone(kind: Int, ms: Int) {
    executor.execute {
        runCatching {
            val tg = toneGenerator ?: ToneGenerator(AudioManager.STREAM_MUSIC, 80).also { toneGenerator = it }
            tg.startTone(kind, ms)
        }
    }
}

/** Which beeps also get a ToneGenerator tone (rep and UI sounds are too frequent for a double beep). */
private fun backupTone(sfx: Sfx) = when (sfx) {
    Sfx.SET_DONE, Sfx.SUCCESS -> ToneGenerator.TONE_PROP_ACK to 200
    Sfx.WARMUP_DONE, Sfx.GO, Sfx.TICK -> ToneGenerator.TONE_PROP_BEEP to 100
    Sfx.REST_OVER, Sfx.REST_END -> ToneGenerator.TONE_PROP_BEEP2 to 250
    Sfx.MISS -> ToneGenerator.TONE_SUP_ERROR to 300
    else -> null
}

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
    // The ToneGenerator beep sounds together with the last note of the queued sound (REST_END: after
    // three ticks of 1 s plus 300 ms; REST_OVER: its 5th note starts after 300 ms), on the same clock.
    if (sfx == Sfx.REST_END || sfx == Sfx.REST_OVER) {
        val lastNoteAt = if (sfx == Sfx.REST_END) 3_300L else 300L
        val t = Runnable { pendingTone = null; tone(ToneGenerator.TONE_PROP_BEEP2, 250) }
        pendingTone = t
        handler.postDelayed(t, delay + lastNoteAt)
    }
    val r = Runnable { pending = null; playPcm(sfx, render, backup = false); val held = wakeLock; handler.postDelayed({ if (wakeLock === held) releaseWake() }, 5_000L) }
    pending = r
    handler.postDelayed(r, delay)
}

internal actual fun cancelScheduledPcm() {
    pending?.let { handler.removeCallbacks(it) }
    pending = null
    pendingTone?.let { handler.removeCallbacks(it) }
    pendingTone = null
    releaseWake()
}

/** Each sound lives in a static [AudioTrack], built on first use. */
internal actual fun playPcm(sfx: Sfx, render: () -> ShortArray) = playPcm(sfx, render, backup = true)

private fun playPcm(sfx: Sfx, render: () -> ShortArray, backup: Boolean) {
    if (backup) backupTone(sfx)?.let { (kind, ms) -> tone(kind, ms) }
    executor.execute {
        runCatching {
            val track = tracks.getOrPut(sfx) { build(render()) }
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.reloadStaticData()
            track.play()
        }
    }
}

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
    track.write(pcm, 0, pcm.size)
    return track
}
