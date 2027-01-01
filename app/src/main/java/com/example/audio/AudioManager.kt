package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.model.MusicTheme
import com.example.model.WorldId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class SfxEvent {
    JUMP,
    DOUBLE_JUMP,
    LAND,
    COIN,
    STAR,
    GEM,
    POWER_UP,
    DASH,
    FIREBALL,
    SHIELD_BREAK,
    ENEMY_STOMP,
    HURT,
    CHECKPOINT,
    SWITCH,
    DOOR_OPEN,
    CRYSTAL_FRAGMENT,
    LEVEL_COMPLETE,
    GAME_OVER,
    BUTTON,
    CRYSTAL_SHATTER,
    MAGIC_ENERGY,
    HOLLOW_WIND,
    PORTAL_ACTIVATE,
    FOOTSTEP,
    STORY_REVEAL
}

class AudioManager(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

    @Volatile
    var musicVolume: Float = 0.7f
        set(value) {
            field = value.coerceIn(0f, 1f)
            if (field <= 0.01f) {
                musicTrack?.setVolume(0f)
            } else if (!isPaused) {
                musicTrack?.setVolume(effectiveMusicGain())
            }
        }

    @Volatile
    var sfxVolume: Float = 0.85f

    @Volatile
    var vibrationEnabled: Boolean = true

    @Volatile
    private var isPaused = false

    @Volatile
    private var isCutsceneDucked = false

    private fun effectiveMusicGain(): Float =
        if (isCutsceneDucked) (musicVolume * 0.11f).coerceIn(0f, 1f)
        else (musicVolume * 0.32f).coerceIn(0f, 1f)

    fun setCutsceneDucking(ducked: Boolean) {
        isCutsceneDucked = ducked
        if (!isPaused) {
            runCatching {
                musicTrack?.setVolume(if (musicVolume <= 0.01f) 0f else effectiveMusicGain())
            }
        }
    }

    private var currentMusicTheme: MusicTheme? = null
    private var musicJob: Job? = null
    private var musicTrack: AudioTrack? = null

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    fun startMusic(worldId: WorldId) {
        val theme = when (worldId) {
            WorldId.GREEN_FOREST -> MusicTheme.GREEN_FOREST
            WorldId.FROZEN_KINGDOM -> MusicTheme.FROZEN_KINGDOM
            WorldId.LOST_DESERT -> MusicTheme.LOST_DESERT
            WorldId.CRYSTAL_CAVES -> MusicTheme.CRYSTAL_CAVES
            WorldId.SKY_KINGDOM -> MusicTheme.SKY_KINGDOM
        }
        startMusicTheme(theme)
    }

    fun startMusicTheme(theme: MusicTheme) {
        if (currentMusicTheme == theme && musicJob?.isActive == true) {
            if (!isPaused) {
                musicTrack?.setVolume(if (musicVolume <= 0.01f) 0f else effectiveMusicGain())
            }
            return
        }
        stopMusic()
        currentMusicTheme = theme
        musicJob = scope.launch {
            val pcm = buildThemeLoop(theme)
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(maxOf(pcm.size.coerceAtMost(sampleRate * 2), 8192))
                    .build()
            }.getOrNull() ?: return@launch

            musicTrack = track
            track.setVolume(if (isPaused || musicVolume <= 0.01f) 0f else effectiveMusicGain())
            runCatching { track.play() }

            val chunkSize = 4096
            var offset = 0
            while (isActive) {
                if (isPaused || musicVolume <= 0.01f) {
                    kotlinx.coroutines.delay(80L)
                    continue
                }
                val end = (offset + chunkSize).coerceAtMost(pcm.size)
                val written = runCatching { track.write(pcm, offset, end - offset) }.getOrDefault(0)
                if (written <= 0) {
                    kotlinx.coroutines.delay(40L)
                }
                offset = if (end >= pcm.size) 0 else end
            }
            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    fun stopMusic() {
        musicJob?.cancel()
        musicJob = null
        val old = musicTrack
        musicTrack = null
        currentMusicTheme = null
        if (old != null) {
            runCatching {
                old.stop()
                old.release()
            }
        }
    }

    fun pause() {
        isPaused = true
        runCatching { musicTrack?.setVolume(0f) }
    }

    fun resume() {
        isPaused = false
        runCatching { musicTrack?.setVolume(if (musicVolume <= 0.01f) 0f else effectiveMusicGain()) }
    }

    fun release() {
        stopMusic()
        scope.cancel()
    }

    fun playSfx(event: SfxEvent) {
        if (event == SfxEvent.HURT || event == SfxEvent.SHIELD_BREAK || event == SfxEvent.CRYSTAL_FRAGMENT || event == SfxEvent.ENEMY_STOMP) {
            vibrate(if (event == SfxEvent.HURT) 55L else 28L)
        }
        val vol = sfxVolume
        if (vol <= 0.01f) return

        scope.launch {
            val samples = synthesizeSfx(event)
            playOneShot(samples, vol)
        }
    }

    fun vibrate(durationMs: Long) {
        if (!vibrationEnabled) return
        val v = vibrator ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
        }
    }

    private fun playOneShot(pcm: ShortArray, volume: Float) {
        if (pcm.isEmpty()) return
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
        }.getOrNull() ?: return

        runCatching {
            track.write(pcm, 0, pcm.size)
            track.setVolume((volume * 0.55f).coerceIn(0f, 1f))
            track.play()
            val durationMs = (pcm.size * 1000L / sampleRate) + 40L
            Thread.sleep(durationMs)
            track.stop()
            track.release()
        }
    }

    private fun synthesizeSfx(event: SfxEvent): ShortArray = when (event) {
        SfxEvent.JUMP -> sweep(310f, 640f, 0.13f, wave = Wave.TRIANGLE)
        SfxEvent.DOUBLE_JUMP -> sweep(440f, 880f, 0.14f, wave = Wave.SINE)
        SfxEvent.LAND -> sweep(140f, 75f, 0.07f, wave = Wave.SINE, amp = 0.5f)
        SfxEvent.COIN -> notes(listOf(988f to 0.055f, 1319f to 0.11f), Wave.SINE)
        SfxEvent.STAR -> notes(listOf(523f to 0.07f, 659f to 0.07f, 784f to 0.07f, 1047f to 0.16f), Wave.TRIANGLE)
        SfxEvent.GEM -> notes(listOf(880f to 0.06f, 1175f to 0.06f, 1568f to 0.14f), Wave.SINE)
        SfxEvent.POWER_UP -> notes(listOf(440f to 0.06f, 554f to 0.06f, 659f to 0.06f, 880f to 0.08f, 1109f to 0.16f), Wave.TRIANGLE)
        SfxEvent.DASH -> sweep(760f, 220f, 0.16f, wave = Wave.NOISE_MIX, amp = 0.7f)
        SfxEvent.FIREBALL -> sweep(620f, 190f, 0.14f, wave = Wave.TRIANGLE, amp = 0.75f)
        SfxEvent.SHIELD_BREAK -> sweep(980f, 180f, 0.22f, wave = Wave.NOISE_MIX, amp = 0.75f)
        SfxEvent.ENEMY_STOMP -> sweep(240f, 540f, 0.10f, wave = Wave.SQUARE_SOFT, amp = 0.6f)
        SfxEvent.HURT -> notes(listOf(280f to 0.09f, 210f to 0.12f, 150f to 0.16f), Wave.SQUARE_SOFT)
        SfxEvent.CHECKPOINT -> notes(listOf(587f to 0.08f, 784f to 0.08f, 1175f to 0.18f), Wave.SINE)
        SfxEvent.SWITCH -> notes(listOf(420f to 0.06f, 630f to 0.09f), Wave.SQUARE_SOFT)
        SfxEvent.DOOR_OPEN -> sweep(180f, 440f, 0.28f, wave = Wave.TRIANGLE, amp = 0.65f)
        SfxEvent.CRYSTAL_FRAGMENT -> notes(
            listOf(523f to 0.09f, 659f to 0.09f, 784f to 0.09f, 988f to 0.09f, 1047f to 0.12f, 1568f to 0.30f),
            Wave.SINE
        )
        SfxEvent.LEVEL_COMPLETE -> notes(
            listOf(523f to 0.10f, 659f to 0.10f, 784f to 0.10f, 1047f to 0.18f, 784f to 0.08f, 1047f to 0.32f),
            Wave.TRIANGLE
        )
        SfxEvent.GAME_OVER -> notes(
            listOf(392f to 0.18f, 349f to 0.18f, 330f to 0.18f, 262f to 0.38f),
            Wave.TRIANGLE
        )
        SfxEvent.BUTTON -> sweep(520f, 760f, 0.055f, wave = Wave.SINE, amp = 0.45f)
        SfxEvent.CRYSTAL_SHATTER -> sweep(1680f, 190f, 0.48f, wave = Wave.NOISE_MIX, amp = 0.85f)
        SfxEvent.MAGIC_ENERGY -> notes(listOf(440f to 0.09f, 554f to 0.09f, 659f to 0.09f, 880f to 0.14f, 1175f to 0.22f), Wave.SINE)
        SfxEvent.HOLLOW_WIND -> sweep(240f, 110f, 0.65f, wave = Wave.NOISE_MIX, amp = 0.55f)
        SfxEvent.PORTAL_ACTIVATE -> sweep(260f, 1180f, 0.52f, wave = Wave.TRIANGLE, amp = 0.7f)
        SfxEvent.FOOTSTEP -> sweep(130f, 82f, 0.05f, wave = Wave.SINE, amp = 0.35f)
        SfxEvent.STORY_REVEAL -> notes(listOf(392f to 0.12f, 494f to 0.12f, 587f to 0.16f, 784f to 0.28f), Wave.TRIANGLE)
    }

    private enum class Wave { SINE, TRIANGLE, SQUARE_SOFT, NOISE_MIX }

    private fun sweep(
        startHz: Float,
        endHz: Float,
        duration: Float,
        wave: Wave,
        amp: Float = 0.65f
    ): ShortArray {
        val count = (sampleRate * duration).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = startHz + (endHz - startHz) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-3.2 * t).toFloat() * (1f - t * 0.15f)
            val s = sampleWave(phase, wave, i) * env * amp
            out[i] = (s.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun notes(list: List<Pair<Float, Float>>, wave: Wave): ShortArray {
        val totalSamples = list.sumOf { (sampleRate * it.second).toInt() }
        val out = ShortArray(totalSamples)
        var cursor = 0
        for ((freq, dur) in list) {
            val n = (sampleRate * dur).toInt()
            var phase = 0.0
            for (i in 0 until n) {
                val t = i.toFloat() / n
                phase += 2.0 * PI * freq / sampleRate
                val env = (1f - t * 0.65f) * if (t < 0.06f) t / 0.06f else 1f
                val s = sampleWave(phase, wave, i) * env * 0.65f
                if (cursor + i < out.size) {
                    out[cursor + i] = (s.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt().toShort()
                }
            }
            cursor += n
        }
        return out
    }

    private fun sampleWave(phase: Double, wave: Wave, idx: Int): Float = when (wave) {
        Wave.SINE -> sin(phase).toFloat()
        Wave.TRIANGLE -> ((2.0 / PI) * kotlin.math.asin(sin(phase))).toFloat()
        Wave.SQUARE_SOFT -> (sin(phase) * 0.7 + sin(phase * 3.0) * 0.2).toFloat()
        Wave.NOISE_MIX -> {
            val pseudoNoise = (((idx * 1103515245 + 12345) and 0x7FFFFFFF) / 1073741824.0 - 1.0).toFloat()
            (sin(phase).toFloat() * 0.45f + pseudoNoise * 0.55f)
        }
    }

    private fun buildThemeLoop(theme: MusicTheme): ShortArray {
        data class ThemeScore(
            val bpm: Float,
            val melody: List<Float>,
            val droneRoots: List<Float>,
            val arpSteps: List<Int>,
            val fluteVibrato: Float,
            val fluteWeight: Float,
            val harpWeight: Float,
            val chimeWeight: Float,
            val droneWeight: Float,
            val windNoise: Float
        )

        val score = when (theme) {
            // Ancient Dorian temple anthem (D Dorian)
            MusicTheme.OPENING -> ThemeScore(
                bpm = 72f,
                melody = listOf(
                    293.66f, 0f, 349.23f, 440.00f, 392.00f, 0f, 329.63f, 293.66f,
                    349.23f, 0f, 440.00f, 523.25f, 440.00f, 392.00f, 349.23f, 0f,
                    293.66f, 0f, 392.00f, 440.00f, 587.33f, 0f, 523.25f, 440.00f,
                    392.00f, 349.23f, 329.63f, 0f, 293.66f, 0f, 220.00f, 0f
                ),
                droneRoots = listOf(146.83f, 146.83f, 130.81f, 130.81f, 116.54f, 116.54f, 110.00f, 146.83f),
                arpSteps = listOf(0, 7, 12, 15, 19, 15, 12, 7),
                fluteVibrato = 4.6f,
                fluteWeight = 0.28f,
                harpWeight = 0.20f,
                chimeWeight = 0.14f,
                droneWeight = 0.24f,
                windNoise = 0.025f
            )
            // Warm pastoral ancient flute & harp (G Major / Mixolydian)
            MusicTheme.GREEN_FOREST -> ThemeScore(
                bpm = 96f,
                melody = listOf(
                    392.00f, 440.00f, 493.88f, 0f, 587.33f, 493.88f, 440.00f, 392.00f,
                    329.63f, 392.00f, 493.88f, 0f, 440.00f, 392.00f, 329.63f, 0f,
                    392.00f, 493.88f, 587.33f, 659.25f, 783.99f, 659.25f, 587.33f, 493.88f,
                    440.00f, 0f, 493.88f, 440.00f, 392.00f, 0f, 293.66f, 0f
                ),
                droneRoots = listOf(196.00f, 196.00f, 164.81f, 164.81f, 146.83f, 146.83f, 130.81f, 146.83f),
                arpSteps = listOf(0, 7, 12, 16, 12, 7, 12, 19),
                fluteVibrato = 5.0f,
                fluteWeight = 0.29f,
                harpWeight = 0.24f,
                chimeWeight = 0.08f,
                droneWeight = 0.18f,
                windNoise = 0.015f
            )
            // Shimmering crystalline winter (E Aeolian)
            MusicTheme.FROZEN_KINGDOM -> ThemeScore(
                bpm = 78f,
                melody = listOf(
                    329.63f, 0f, 493.88f, 440.00f, 392.00f, 0f, 369.99f, 0f,
                    329.63f, 392.00f, 493.88f, 587.33f, 659.25f, 0f, 493.88f, 0f,
                    440.00f, 0f, 392.00f, 369.99f, 329.63f, 0f, 246.94f, 0f,
                    293.66f, 329.63f, 392.00f, 0f, 329.63f, 0f, 0f, 0f
                ),
                droneRoots = listOf(164.81f, 164.81f, 130.81f, 130.81f, 146.83f, 146.83f, 123.47f, 164.81f),
                arpSteps = listOf(0, 12, 19, 24, 19, 12, 15, 19),
                fluteVibrato = 4.2f,
                fluteWeight = 0.20f,
                harpWeight = 0.16f,
                chimeWeight = 0.25f,
                droneWeight = 0.20f,
                windNoise = 0.06f
            )
            // Mystic ancient desert Hijaz / Phrygian Dominant (D Hijaz: D Eb F# G A Bb C)
            MusicTheme.LOST_DESERT -> ThemeScore(
                bpm = 88f,
                melody = listOf(
                    293.66f, 311.13f, 369.99f, 0f, 392.00f, 369.99f, 311.13f, 293.66f,
                    440.00f, 0f, 392.00f, 369.99f, 392.00f, 0f, 311.13f, 0f,
                    293.66f, 369.99f, 440.00f, 466.16f, 440.00f, 392.00f, 369.99f, 311.13f,
                    293.66f, 0f, 311.13f, 369.99f, 293.66f, 0f, 220.00f, 0f
                ),
                droneRoots = listOf(146.83f, 146.83f, 146.83f, 155.56f, 146.83f, 146.83f, 110.00f, 146.83f),
                arpSteps = listOf(0, 7, 12, 16, 12, 7, 13, 7),
                fluteVibrato = 5.6f,
                fluteWeight = 0.30f,
                harpWeight = 0.24f,
                chimeWeight = 0.06f,
                droneWeight = 0.24f,
                windNoise = 0.03f
            )
            // Resonant subterranean echoing crystal chimes (C Minor / Dorian)
            MusicTheme.CRYSTAL_CAVES -> ThemeScore(
                bpm = 72f,
                melody = listOf(
                    261.63f, 0f, 392.00f, 0f, 311.13f, 0f, 349.23f, 0f,
                    392.00f, 0f, 466.16f, 0f, 523.25f, 0f, 392.00f, 0f,
                    311.13f, 0f, 392.00f, 0f, 440.00f, 0f, 349.23f, 0f,
                    293.66f, 0f, 311.13f, 0f, 261.63f, 0f, 0f, 0f
                ),
                droneRoots = listOf(130.81f, 130.81f, 116.54f, 116.54f, 103.83f, 103.83f, 98.00f, 130.81f),
                arpSteps = listOf(0, 12, 15, 19, 24, 19, 15, 12),
                fluteVibrato = 3.8f,
                fluteWeight = 0.16f,
                harpWeight = 0.18f,
                chimeWeight = 0.28f,
                droneWeight = 0.26f,
                windNoise = 0.015f
            )
            // Soaring heroic citadel above the clouds (C Lydian / Major)
            MusicTheme.SKY_KINGDOM -> ThemeScore(
                bpm = 104f,
                melody = listOf(
                    392.00f, 0f, 523.25f, 587.33f, 659.25f, 0f, 783.99f, 659.25f,
                    587.33f, 0f, 523.25f, 493.88f, 523.25f, 0f, 392.00f, 0f,
                    523.25f, 587.33f, 659.25f, 783.99f, 880.00f, 0f, 783.99f, 659.25f,
                    740.00f, 0f, 783.99f, 659.25f, 523.25f, 0f, 392.00f, 0f
                ),
                droneRoots = listOf(130.81f, 130.81f, 196.00f, 196.00f, 174.61f, 174.61f, 164.81f, 196.00f),
                arpSteps = listOf(0, 7, 12, 16, 19, 24, 19, 16),
                fluteVibrato = 4.9f,
                fluteWeight = 0.28f,
                harpWeight = 0.26f,
                chimeWeight = 0.16f,
                droneWeight = 0.22f,
                windNoise = 0.02f
            )
            // Triumphant warm orchestral finale (F Major)
            MusicTheme.ENDING -> ThemeScore(
                bpm = 72f,
                melody = listOf(
                    349.23f, 0f, 440.00f, 523.25f, 698.46f, 0f, 659.25f, 523.25f,
                    587.33f, 0f, 523.25f, 440.00f, 392.00f, 0f, 440.00f, 0f,
                    349.23f, 440.00f, 523.25f, 698.46f, 783.99f, 0f, 698.46f, 523.25f,
                    587.33f, 0f, 523.25f, 440.00f, 349.23f, 0f, 0f, 0f
                ),
                droneRoots = listOf(174.61f, 174.61f, 146.83f, 146.83f, 116.54f, 116.54f, 130.81f, 174.61f),
                arpSteps = listOf(0, 7, 12, 16, 19, 24, 19, 12),
                fluteVibrato = 4.5f,
                fluteWeight = 0.28f,
                harpWeight = 0.26f,
                chimeWeight = 0.18f,
                droneWeight = 0.24f,
                windNoise = 0.015f
            )
        }

        val beatSec = 60f / score.bpm
        val stepSamples = (sampleRate * beatSec * 0.5f).toInt().coerceAtLeast(1)
        val total = stepSamples * score.melody.size
        val mix = FloatArray(total)

        // 1. Continuous ancient fifth drone & warm ambient wind bed
        var dronePhase1 = 0.0
        var dronePhase2 = 0.0
        var dronePhase3 = 0.0
        var windFilter = 0f
        var noiseState = 1234567
        val chordBlock = (stepSamples * 4).coerceAtLeast(1)
        for (i in 0 until total) {
            val chordIdx = (i / chordBlock) % score.droneRoots.size
            val root = score.droneRoots[chordIdx]
            dronePhase1 += 2.0 * PI * root / sampleRate
            dronePhase2 += 2.0 * PI * (root * 1.4983f) / sampleRate // warm fifth
            dronePhase3 += 2.0 * PI * (root * 0.5f) / sampleRate   // soft sub-octave
            val breath = 0.72f + 0.28f * sin(2.0 * PI * i / (sampleRate * 6.5)).toFloat()
            val drone = (sin(dronePhase1).toFloat() * 0.52f +
                sin(dronePhase2).toFloat() * 0.30f +
                sin(dronePhase3).toFloat() * 0.18f) * breath * score.droneWeight

            noiseState = noiseState * 1103515245 + 12345
            val white = (((noiseState ushr 16) and 0x7FFF) / 16384f) - 1f
            windFilter += (white - windFilter) * 0.025f
            val wind = windFilter * score.windNoise * (0.65f + 0.35f * sin(2.0 * PI * i / (sampleRate * 9.0)).toFloat())
            mix[i] += drone + wind
        }

        // 2. Plucked ancient harp / lyre / oud arpeggio + temple bell chimes
        for (step in score.melody.indices) {
            val start = step * stepSamples
            val root = score.droneRoots[(step / 4) % score.droneRoots.size]
            val semi = score.arpSteps[step % score.arpSteps.size]
            val harpFreq = root * Math.pow(2.0, semi / 12.0).toFloat()
            val harpLen = (sampleRate * 1.35f).toInt()
            var hp = 0.0
            for (i in 0 until harpLen) {
                val idx = (start + i) % total
                val t = i.toFloat() / sampleRate
                hp += 2.0 * PI * harpFreq / sampleRate
                val env = (if (t < 0.008f) t / 0.008f else 1f) * exp(-3.4 * t).toFloat()
                val pluck = (sin(hp).toFloat() * 0.68f +
                    sin(hp * 2.0).toFloat() * 0.22f * exp(-5.0 * t).toFloat() +
                    sin(hp * 3.0).toFloat() * 0.10f * exp(-8.0 * t).toFloat()) * env * score.harpWeight
                mix[idx] += pluck
            }

            // Occasional shimmering temple chime on strong beats
            if (step % 4 == 0 && score.chimeWeight > 0.01f) {
                val chimeBase = if (score.melody[step] > 0f) score.melody[step] * 2f else harpFreq * 2f
                val chimeLen = (sampleRate * 1.9f).toInt()
                var cp = 0.0
                for (i in 0 until chimeLen) {
                    val idx = (start + i) % total
                    val t = i.toFloat() / sampleRate
                    cp += 2.0 * PI * chimeBase / sampleRate
                    val env = (if (t < 0.012f) t / 0.012f else 1f) * exp(-2.1 * t).toFloat()
                    val bell = (sin(cp).toFloat() * 0.72f +
                        sin(cp * 2.005).toFloat() * 0.18f +
                        sin(cp * 2.99).toFloat() * 0.10f) * env * score.chimeWeight
                    mix[idx] += bell
                }
            }
        }

        // 3. Expressive ancient bamboo/wooden flute melody with gentle vibrato & echo tail
        for (step in score.melody.indices) {
            val baseFreq = score.melody[step]
            if (baseFreq <= 0f) continue
            // Hold note slightly longer if followed by a rest for natural phrasing
            var holdSteps = 1
            while (step + holdSteps < score.melody.size && score.melody[step + holdSteps] <= 0f && holdSteps < 3) {
                holdSteps++
            }
            val start = step * stepSamples
            val noteLen = (stepSamples * holdSteps * 0.96f).toInt().coerceAtLeast(1)
            val tailLen = (sampleRate * 0.45f).toInt()
            var fp = 0.0
            for (i in 0 until (noteLen + tailLen)) {
                val idx = (start + i) % total
                val t = i.toFloat() / sampleRate
                val vibrato = if (t > 0.14f) sin(2.0 * PI * score.fluteVibrato * t).toFloat() * 0.006f else 0f
                fp += 2.0 * PI * (baseFreq * (1f + vibrato)) / sampleRate
                val env = when {
                    i < (sampleRate * 0.045f).toInt() -> i.toFloat() / (sampleRate * 0.045f).coerceAtLeast(1f)
                    i < noteLen -> 0.88f + 0.12f * exp(-2.0 * t).toFloat()
                    else -> exp(-5.8 * ((i - noteLen).toFloat() / sampleRate)).toFloat() * 0.88f
                }
                val tone = (sin(fp).toFloat() * 0.78f +
                    sin(fp * 2.0).toFloat() * 0.16f +
                    sin(fp * 3.0).toFloat() * 0.06f) * env * score.fluteWeight
                mix[idx] += tone
                // Soft cavern/hall echo
                val echoIdx = (idx + (sampleRate * 0.28f).toInt()) % total
                mix[echoIdx] += tone * 0.18f
            }
        }

        // Normalize gently so loops never clip and keep warm dynamic headroom
        var peak = 0.01f
        for (s in mix) {
            val a = kotlin.math.abs(s)
            if (a > peak) peak = a
        }
        val norm = if (peak > 0.88f) 0.88f / peak else 1f
        val out = ShortArray(total)
        for (i in 0 until total) {
            out[i] = ((mix[i] * norm).coerceIn(-0.98f, 0.98f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
