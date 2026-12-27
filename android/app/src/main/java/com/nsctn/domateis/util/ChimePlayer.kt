package com.nsctn.domateis.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.nsctn.domateis.model.ChimeSound
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * 4 dahili sentezlenmiş zil sesini ve kullanıcının cihazdan seçtiği özel ses dosyalarını
 * harici kütüphane olmadan, güvenli zaman aşımı ve geri dönüş (fallback) korumasıyla çalar.
 */
object ChimePlayer {

    private const val SAMPLE_RATE = 22050
    private const val MAX_CUSTOM_ALARM_MS = 12_000L
    private const val MAX_CUSTOM_PREVIEW_MS = 8_000L

    private val pcmCache = ConcurrentHashMap<ChimeSound, ShortArray>()
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var activeMediaPlayer: MediaPlayer? = null

    private var stopMediaRunnable: Runnable? = null

    fun playCompletionChime(
        context: Context,
        soundEnabled: Boolean,
        sound: ChimeSound = ChimeSound.ZEN_CHIME,
        volumePercent: Int = PreferencesManager.DEFAULT_VOLUME,
        customUri: String? = null,
        onPlaybackFinished: (() -> Unit)? = null
    ) {
        val appContext = context.applicationContext
        vibrateGently(appContext)
        if (!soundEnabled) {
            onPlaybackFinished?.invoke()
            return
        }

        if (!customUri.isNullOrBlank()) {
            playCustomAudio(
                context = appContext,
                uriString = customUri,
                volumePercent = volumePercent,
                maxDurationMs = MAX_CUSTOM_ALARM_MS,
                onError = {
                    playSynthesized(sound, volumePercent, onPlaybackFinished)
                },
                onFinished = onPlaybackFinished
            )
        } else {
            playSynthesized(sound, volumePercent, onPlaybackFinished)
        }
    }

    fun playPreview(sound: ChimeSound, volumePercent: Int) {
        stopPreview()
        playSynthesized(sound, volumePercent, onFinished = null)
    }

    fun playCustomPreview(
        context: Context,
        uriString: String,
        volumePercent: Int,
        onError: (() -> Unit)? = null
    ) {
        stopPreview()
        playCustomAudio(
            context = context.applicationContext,
            uriString = uriString,
            volumePercent = volumePercent,
            maxDurationMs = MAX_CUSTOM_PREVIEW_MS,
            onError = onError,
            onFinished = null
        )
    }

    fun vibratePreview(context: Context) {
        stopPreview()
        vibrateGently(context.applicationContext)
    }

    fun stopPreview() {
        val currentTrack = activeTrack
        activeTrack = null
        if (currentTrack != null) {
            runCatching {
                if (currentTrack.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    currentTrack.stop()
                }
                currentTrack.release()
            }
        }

        stopMediaRunnable?.let { mainHandler.removeCallbacks(it) }
        stopMediaRunnable = null

        val currentPlayer = activeMediaPlayer
        activeMediaPlayer = null
        if (currentPlayer != null) {
            runCatching {
                if (currentPlayer.isPlaying) {
                    currentPlayer.stop()
                }
                currentPlayer.reset()
                currentPlayer.release()
            }
        }
    }

    private fun playCustomAudio(
        context: Context,
        uriString: String,
        volumePercent: Int,
        maxDurationMs: Long,
        onError: (() -> Unit)?,
        onFinished: (() -> Unit)?
    ) {
        val gain = volumePercent.coerceIn(PreferencesManager.MIN_VOLUME, PreferencesManager.MAX_VOLUME) / 100f
        mainHandler.post {
            stopPreview()
            val player = MediaPlayer()
            var finishedNotified = false

            fun notifyDoneOnce() {
                if (!finishedNotified) {
                    finishedNotified = true
                    onFinished?.invoke()
                }
            }

            fun cleanupPlayer(target: MediaPlayer) {
                stopMediaRunnable?.let { mainHandler.removeCallbacks(it) }
                stopMediaRunnable = null
                if (activeMediaPlayer === target) {
                    activeMediaPlayer = null
                }
                runCatching {
                    if (target.isPlaying) target.stop()
                    target.reset()
                    target.release()
                }
            }

            runCatching {
                val uri = Uri.parse(uriString)
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                player.setDataSource(context, uri)
                player.setVolume(gain, gain)

                player.setOnPreparedListener { mp ->
                    if (activeMediaPlayer !== mp) {
                        cleanupPlayer(mp)
                        return@setOnPreparedListener
                    }
                    mp.start()
                    val timeoutRunnable = Runnable {
                        cleanupPlayer(mp)
                        notifyDoneOnce()
                    }
                    stopMediaRunnable = timeoutRunnable
                    mainHandler.postDelayed(timeoutRunnable, maxDurationMs)
                }

                player.setOnCompletionListener { mp ->
                    cleanupPlayer(mp)
                    notifyDoneOnce()
                }

                player.setOnErrorListener { mp, _, _ ->
                    cleanupPlayer(mp)
                    onError?.invoke() ?: notifyDoneOnce()
                    true
                }

                activeMediaPlayer = player
                player.prepareAsync()
            }.onFailure {
                cleanupPlayer(player)
                onError?.invoke() ?: notifyDoneOnce()
            }
        }
    }

    private fun playSynthesized(
        sound: ChimeSound,
        volumePercent: Int,
        onFinished: (() -> Unit)?
    ) {
        val gain = (volumePercent.coerceIn(PreferencesManager.MIN_VOLUME, PreferencesManager.MAX_VOLUME) / 100f)

        thread(name = "domateis-chime", isDaemon = true) {
            var createdTrack: AudioTrack? = null
            runCatching {
                val pcm = pcmCache.getOrPut(sound) { synthesize(sound) }
                val durationMs = (pcm.size * 1000L) / SAMPLE_RATE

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
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                createdTrack = track
                track.write(pcm, 0, pcm.size)
                track.setVolume(gain)

                stopPreview()
                activeTrack = track
                track.play()

                Thread.sleep(durationMs + 120L)
            }
            val trackToClean = createdTrack
            if (trackToClean != null) {
                if (activeTrack === trackToClean) {
                    activeTrack = null
                }
                runCatching {
                    if (trackToClean.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        trackToClean.stop()
                    }
                    trackToClean.release()
                }
            }
            if (onFinished != null) {
                mainHandler.post { onFinished.invoke() }
            }
        }
    }

    private fun synthesize(sound: ChimeSound): ShortArray = when (sound) {
        ChimeSound.ZEN_CHIME -> synthesizeZenChime()
        ChimeSound.CRYSTAL_BELL -> synthesizeCrystalBell()
        ChimeSound.SINGING_BOWL -> synthesizeSingingBowl()
        ChimeSound.SOFT_MARIMBA -> synthesizeSoftMarimba()
    }

    /** İki notalı dengeli Zen akoru (C5 -> G5) */
    private fun synthesizeZenChime(): ShortArray {
        val durationSec = 1.25
        val numSamples = (SAMPLE_RATE * durationSec).toInt()
        val pcm = ShortArray(numSamples)
        val f1 = 523.25
        val f2 = 783.99
        val note2Start = (SAMPLE_RATE * 0.22).toInt()

        for (i in 0 until numSamples) {
            val t1 = i.toDouble() / SAMPLE_RATE
            val env1 = exp(-3.4 * t1) * (1.0 - exp(-90.0 * t1))
            var sample = sin(2.0 * PI * f1 * t1) * env1 * 0.48

            if (i >= note2Start) {
                val t2 = (i - note2Start).toDouble() / SAMPLE_RATE
                val env2 = exp(-3.0 * t2) * (1.0 - exp(-90.0 * t2))
                sample += sin(2.0 * PI * f2 * t2) * env2 * 0.42
            }
            pcm[i] = toPcm16(sample)
        }
        return pcm
    }

    /** Üç notalı berrak kristal çan arpeji (E5 -> B5 -> E6) */
    private fun synthesizeCrystalBell(): ShortArray {
        val durationSec = 1.35
        val numSamples = (SAMPLE_RATE * durationSec).toInt()
        val pcm = ShortArray(numSamples)
        val notes = doubleArrayOf(659.25, 987.77, 1318.51)
        val starts = intArrayOf(0, (SAMPLE_RATE * 0.16).toInt(), (SAMPLE_RATE * 0.32).toInt())

        for (i in 0 until numSamples) {
            var sample = 0.0
            for (n in notes.indices) {
                if (i >= starts[n]) {
                    val t = (i - starts[n]).toDouble() / SAMPLE_RATE
                    val env = exp(-4.2 * t) * (1.0 - exp(-140.0 * t))
                    val fundamental = sin(2.0 * PI * notes[n] * t)
                    val shimmer = sin(2.0 * PI * (notes[n] * 2.0) * t) * 0.22
                    sample += (fundamental + shimmer) * env * 0.32
                }
            }
            pcm[i] = toPcm16(sample)
        }
        return pcm
    }

    /** Derin ve sıcak rezonanslı Tibet kasesi (D4 + A4 + D5) */
    private fun synthesizeSingingBowl(): ShortArray {
        val durationSec = 1.65
        val numSamples = (SAMPLE_RATE * durationSec).toInt()
        val pcm = ShortArray(numSamples)
        val f1 = 293.66
        val f2 = 440.00
        val f3 = 587.33

        for (i in 0 until numSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = 1.0 - exp(-28.0 * t)
            val decay = exp(-1.85 * t)
            val shimmer = 1.0 + 0.06 * sin(2.0 * PI * 4.5 * t)
            val wave = sin(2.0 * PI * f1 * t) * 0.46 +
                sin(2.0 * PI * f2 * t) * 0.28 +
                sin(2.0 * PI * f3 * t) * 0.18
            pcm[i] = toPcm16(wave * attack * decay * shimmer)
        }
        return pcm
    }

    /** Yumuşak ahşap marimba akoru (F4 -> A4 -> C5 -> F5) */
    private fun synthesizeSoftMarimba(): ShortArray {
        val durationSec = 1.15
        val numSamples = (SAMPLE_RATE * durationSec).toInt()
        val pcm = ShortArray(numSamples)
        val notes = doubleArrayOf(349.23, 440.00, 523.25, 698.46)
        val starts = intArrayOf(
            0,
            (SAMPLE_RATE * 0.11).toInt(),
            (SAMPLE_RATE * 0.22).toInt(),
            (SAMPLE_RATE * 0.34).toInt()
        )

        for (i in 0 until numSamples) {
            var sample = 0.0
            for (n in notes.indices) {
                if (i >= starts[n]) {
                    val t = (i - starts[n]).toDouble() / SAMPLE_RATE
                    val env = exp(-7.2 * t) * (1.0 - exp(-180.0 * t))
                    val woody = sin(2.0 * PI * notes[n] * t) +
                        sin(2.0 * PI * (notes[n] * 4.0) * t) * exp(-18.0 * t) * 0.18
                    sample += woody * env * 0.36
                }
            }
            pcm[i] = toPcm16(sample)
        }
        return pcm
    }

    private fun toPcm16(sample: Double): Short =
        (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()

    @Suppress("DEPRECATION")
    private fun vibrateGently(context: Context) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0, 70, 90, 90)
                val amplitudes = intArrayOf(0, 110, 0, 140)
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                vibrator.vibrate(longArrayOf(0, 70, 90, 90), -1)
            }
        }
    }
}
