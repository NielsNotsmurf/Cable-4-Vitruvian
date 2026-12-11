package nl.nielsnotsmurf.cleanui.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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

// The rest beep is queued on the audio clock, as the web does: one AudioTrack holds silence for the
// whole rest followed by the beep, and is started right away. The audio system then plays it at the
// right moment by itself, also with the screen off or the app in the background, when a Handler timer
// is frozen (the beep then only sounded after returning to the app). Rests over [MAX_AUDIO_CLOCK_MS]
// (a lot of memory) and a failed build fall back to a Handler timer; a partial wake lock covers both.
private const val MAX_AUDIO_CLOCK_MS = 180_000L
private var restTrack: AudioTrack? = null // only touched on [executor]

private fun stopRestTrack() {
    restTrack?.let { runCatching { it.stop() }; runCatching { it.release() } }
    restTrack = null
}

internal actual fun schedulePcm(sfx: Sfx, delayMs: Long, render: () -> ShortArray) {
    cancelScheduledPcm()
    val delay = delayMs.coerceAtLeast(0L)
    val queuedAt = SystemClock.elapsedRealtime()
    executor.execute { runCatching { cuePool() } }
    runCatching {
        val pm = soundContext?.getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "vitruvian:restBeep")?.also {
            it.setReferenceCounted(false)
            it.acquire(delay + 5_000L)
        }
    }
    val release = { val held = wakeLock; handler.postDelayed({ if (wakeLock === held) releaseWake() }, 5_000L) }
    val fallback = {
        handler.post {
            val r = Runnable { pending = null; playPcm(sfx, render); release() }
            pending = r
            handler.postDelayed(r, (delay - (SystemClock.elapsedRealtime() - queuedAt)).coerceAtLeast(0L))
        }
    }
    if (delay > MAX_AUDIO_CLOCK_MS) { fallback(); return }
    executor.execute {
        val ok = runCatching {
            val beep = render()
            // Time already spent here and the start-up of the track are taken off the silence.
            val lead = ((delay - (SystemClock.elapsedRealtime() - queuedAt) - 60L).coerceAtLeast(0L) * CleanSounds.RATE / 1000).toInt()
            val pcm = ShortArray(lead + beep.size)
            beep.copyInto(pcm, lead)
            val track = build(pcm)
            stopRestTrack()
            restTrack = track
            track.setVolume(1f)
            track.play()
        }.isSuccess
        if (!ok) fallback()
    }
}

internal actual fun cancelScheduledPcm() {
    pending?.let { handler.removeCallbacks(it) }
    pending = null
    releaseWake()
    executor.execute { stopRestTrack() }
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

// Phoenix-style cues: recorded sounds (the app's beep and restover) in a SoundPool on the media stream,
// full volume, no audio focus. Loaded ahead (when a rest is queued) so the cue plays at once.
private var cuePool: SoundPool? = null
private val cueIds = HashMap<String, Int>() // only touched on [executor]

private fun cuePool(): SoundPool? {
    cuePool?.let { return it }
    val ctx = soundContext ?: return null
    val pool = SoundPool.Builder()
        .setMaxStreams(3)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()
    for (name in listOf("beep", "restover")) {
        val res = ctx.resources.getIdentifier(name, "raw", ctx.packageName)
        if (res != 0) cueIds[name] = pool.load(ctx, res, 1)
    }
    cuePool = pool
    return pool
}

internal actual fun playPhoenixCue(secondsLeft: Int) {
    executor.execute {
        runCatching {
            val pool = cuePool() ?: return@runCatching
            val id = cueIds[if (secondsLeft <= 4) "restover" else "beep"] ?: return@runCatching
            pool.play(id, 1f, 1f, 1, 0, 1f)
        }
    }
}
