package com.example.ui.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.domain.model.AudioSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class MusicMood(
    val titleAr: String,
    val titleEn: String,
    val scaleHz: List<Float>,
    val stepDurationMs: Long
) {
    AMBIENT_LOBBY(
        "أجواء الصالة الهادئة",
        "Lobby Ambient Synth",
        listOf(220f, 261.63f, 329.63f, 392f, 329.63f, 293.66f),
        420L
    ),
    BATTLE_ENERGETIC(
        "حماس المواجهة القتالية",
        "Esports Battle Pulse",
        listOf(146.83f, 220f, 293.66f, 220f, 329.63f, 349.23f, 293.66f, 440f),
        210L
    ),
    BRAIN_CALM(
        "تركيز الألغاز والذكاء",
        "Focus Tactical Pad",
        listOf(261.63f, 329.63f, 392f, 493.88f, 392f, 329.63f),
        480L
    ),
    VICTORY(
        "نغمة الانتصار",
        "Victory Fanfare",
        listOf(392f, 493.88f, 587.33f, 783.99f),
        220L
    )
}

enum class SfxCue(
    val baseFreqHz: Float,
    val endFreqHz: Float,
    val durationMs: Int
) {
    CLICK(640f, 820f, 42),
    NAVIGATE(440f, 590f, 68),
    MENU_OPEN(380f, 680f, 95),
    NOTIFICATION(784f, 1046f, 115),
    CHALLENGE(330f, 660f, 140),
    MATCH_START(260f, 520f, 180),
    VICTORY(523.25f, 1046.5f, 240),
    DEFEAT(320f, 140f, 220),
    REWARD_CELEBRATION(659.25f, 1318.5f, 210)
}

/**
 * Pure Android AudioTrack synthesizer for interactive SFX and adaptive background music.
 * Runs off the main thread and catches AudioTrack init errors cleanly in Robolectric JVM tests.
 */
object ClubAudioEngine {
    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    private var settings: AudioSettings = AudioSettings()

    @Volatile
    private var currentMood: MusicMood = MusicMood.AMBIENT_LOBBY

    private var musicJob: Job? = null

    fun applySettings(newSettings: AudioSettings) {
        val prevMusicActive = settings.musicEnabled && !settings.muteAll && settings.musicVolume > 0.01f
        settings = newSettings
        val shouldPlayMusic = newSettings.musicEnabled && !newSettings.muteAll && newSettings.musicVolume > 0.01f && newSettings.masterVolume > 0.01f
        if (shouldPlayMusic && !prevMusicActive) {
            startMusicLoop()
        } else if (!shouldPlayMusic && prevMusicActive) {
            stopMusicLoop()
        }
    }

    fun setMood(mood: MusicMood) {
        if (currentMood != mood) {
            currentMood = mood
        }
    }

    fun playSfx(cue: SfxCue) {
        val s = settings
        val gain = if (s.muteAll) 0f else (s.masterVolume * s.sfxVolume).coerceIn(0f, 1f)
        if (gain <= 0.02f) return
        scope.launch {
            playToneChunk(
                startHz = cue.baseFreqHz,
                endHz = cue.endFreqHz,
                durationMs = cue.durationMs,
                amplitude = gain * 0.28f
            )
        }
    }

    fun stopAll() {
        stopMusicLoop()
    }

    private fun startMusicLoop() {
        if (musicJob?.isActive == true) return
        musicJob = scope.launch {
            var noteIdx = 0
            while (isActive) {
                val s = settings
                val gain = if (s.muteAll || !s.musicEnabled) 0f else (s.masterVolume * s.musicVolume).coerceIn(0f, 1f)
                if (gain <= 0.01f) {
                    break
                }
                val mood = currentMood
                val freq = mood.scaleHz[noteIdx % mood.scaleHz.size]
                noteIdx++
                val toneDur = (mood.stepDurationMs * 0.72).toInt().coerceIn(90, 380)
                playToneChunk(
                    startHz = freq,
                    endHz = freq * 1.005f,
                    durationMs = toneDur,
                    amplitude = gain * 0.14f,
                    warmHarmonic = true
                )
                delay((mood.stepDurationMs - toneDur).coerceAtLeast(30L))
            }
        }
    }

    private fun stopMusicLoop() {
        musicJob?.cancel()
        musicJob = null
    }

    private fun playToneChunk(
        startHz: Float,
        endHz: Float,
        durationMs: Int,
        amplitude: Float,
        warmHarmonic: Boolean = false
    ) {
        val numSamples = ((SAMPLE_RATE * durationMs) / 1000).coerceAtLeast(256)
        val pcm = ShortArray(numSamples)
        var phase = 0.0
        for (i in 0 until numSamples) {
            val t = i.toFloat() / numSamples
            val freq = startHz + (endHz - startHz) * t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val attack = (t / 0.08f).coerceAtMost(1f)
            val decay = exp(-3.4f * t)
            val wave = if (warmHarmonic) {
                (sin(phase) * 0.75 + sin(phase * 0.5) * 0.25)
            } else {
                sin(phase)
            }
            val sample = (wave * amplitude * attack * decay * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            pcm[i] = sample.toShort()
        }

        runCatching {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return
            val byteSize = maxOf(minBuf, pcm.size * 2)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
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
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(durationMs.toLong() + 18L)
            track.stop()
            track.release()
        }
    }
}
