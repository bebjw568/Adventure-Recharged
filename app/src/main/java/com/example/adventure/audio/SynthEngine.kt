package com.example.adventure.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-asset procedural real-time PCM synthesizer (Android AudioTrack equivalent of Web Audio API).
 * - Initialized lazily on first user gesture.
 * - Composes a looping fantasy-synthwave soundtrack (medieval harpsichord arpeggios + analog pulse bass)
 *   with a dynamically crossfaded driving synth-percussion layer whenever a living dragon or the Black Bat
 *   occupies the player's current room.
 * - Synthesizes crisp polyphonic arcade SFX on demand.
 */
class SynthEngine {
    companion object {
        private const val SAMPLE_RATE = 22050
        private const val TWO_PI = (2.0 * PI)
        private const val CHUNK_SAMPLES = 512
        private const val BPM = 124.0
        private const val BOSS_BPM = 148.0
        private const val SIXTEENTH_SEC = 60.0 / BPM / 4.0
        private const val BOSS_SIXTEENTH_SEC = 60.0 / BOSS_BPM / 4.0

        // D-Dorian / Fantasy Synthwave chord progression (8 bars of 16th-note arpeggios, Hz)
        private val HARPSICHORD_NOTES = doubleArrayOf(
            // Dm (D4, F4, A4, D5)
            293.66, 349.23, 440.00, 587.33, 440.00, 349.23, 523.25, 440.00,
            293.66, 349.23, 440.00, 659.25, 587.33, 440.00, 349.23, 329.63,
            // Bb (Bb3, D4, F4, Bb4)
            233.08, 293.66, 349.23, 466.16, 349.23, 293.66, 440.00, 349.23,
            // C (C4, E4, G4, C5)
            261.63, 329.63, 392.00, 523.25, 392.00, 329.63, 440.00, 392.00,
            // Am (A3, C4, E4, A4)
            220.00, 261.63, 329.63, 440.00, 329.63, 261.63, 392.00, 329.63,
            // Gm (G3, Bb3, D4, G4)
            196.00, 233.08, 293.66, 392.00, 293.66, 233.08, 349.23, 293.66,
            // Dm -> A7 turnaround
            293.66, 349.23, 440.00, 587.33, 440.00, 349.23, 293.66, 261.63,
            220.00, 277.18, 329.63, 440.00, 554.37, 440.00, 329.63, 277.18,
        )

        // Intense Boss Synth-Harpsichord Stem (D Harmonic Minor Bach-meets-Synthwave double-time shred!)
        private val BOSS_HARPSICHORD_NOTES = doubleArrayOf(
            // Dm frantic ascending/descending diminished runs
            293.66, 440.00, 587.33, 698.46, 880.00, 698.46, 587.33, 440.00,
            293.66, 440.00, 659.25, 783.99, 880.00, 783.99, 659.25, 554.37,
            // Gm -> C#dim7 -> Dm -> A7 tension
            392.00, 466.16, 587.33, 783.99, 698.46, 587.33, 466.16, 392.00,
            277.18, 329.63, 466.16, 554.37, 659.25, 554.37, 466.16, 329.63,
            // Bbmaj7 -> A7 climax
            233.08, 349.23, 466.16, 587.33, 698.46, 587.33, 466.16, 349.23,
            220.00, 329.63, 440.00, 554.37, 659.25, 880.00, 783.99, 698.46,
            587.33, 554.37, 440.00, 349.23, 329.63, 293.66, 277.18, 329.63,
            440.00, 554.37, 659.25, 880.00, 1174.66, 880.00, 659.25, 554.37,
        )

        // Analog pulse bass roots per 8-step half-bar
        private val BASS_ROOTS = doubleArrayOf(
            73.42, 73.42,   // D2
            58.27, 65.41,   // Bb1 -> C2
            55.00, 49.00,   // A1 -> G1
            73.42, 55.00,   // D2 -> A1
        )

        private val BOSS_BASS_ROOTS = doubleArrayOf(
            73.42, 73.42,   // D2
            49.00, 69.30,   // G1 -> C#2
            58.27, 55.00,   // Bb1 -> A1
            73.42, 55.00,   // D2 -> A1
        )
    }

    private enum class SfxKind {
        SWORD_SLASH,
        PARRY_CLANG,
        MAGNET_HUM,
        BRIDGE_SHIMMER,
        KEY_UNLOCK,
        BAT_SCREECH,
        DRAGON_ROAR,
        CHALICE_FANFARE,
        BOSS_SHATTER,
        REFLECT_BOLT,
    }

    private class SfxVoice(
        val kind: SfxKind,
        val durationSec: Double,
        var elapsedSec: Double = 0.0,
        var phase: Double = 0.0,
        var phase2: Double = 0.0,
    )

    private val running = AtomicBoolean(false)
    private val initialized = AtomicBoolean(false)
    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var masterVolume: Float = 1.0f

    @Volatile
    private var musicActive: Boolean = false

    @Volatile
    private var bossMusicActive: Boolean = false

    @Volatile
    private var targetCombatMix: Float = 0f

    private var currentCombatMix: Float = 0f
    private val sfxVoices = CopyOnWriteArrayList<SfxVoice>()

    // Soundtrack oscillator accumulators
    private var stepSampleCounter = 0.0
    private var currentStep = 0
    private var harpPhase = 0.0
    private var harpEnv = 0.0
    private var harpFreq = 293.66
    private var bassPhase = 0.0
    private var bassEnv = 0.0
    private var bassFreq = 73.42
    private var kickEnv = 0.0
    private var kickPhase = 0.0
    private var snareEnv = 0.0
    private var hatEnv = 0.0

    /** Lazily initializes and starts the real-time synthesis stream on first user gesture. */
    fun ensureStarted() {
        if (initialized.compareAndSet(false, true)) {
            startSynthThread()
        }
    }

    fun setMusicActive(active: Boolean) {
        musicActive = active
    }

    fun setBossMusicActive(active: Boolean) {
        bossMusicActive = active
    }

    fun setVolume(volume: Float) {
        masterVolume = volume.coerceIn(0f, 1f)
    }

    fun setCombatThreatPresent(threatInRoom: Boolean) {
        targetCombatMix = if (threatInRoom || bossMusicActive) 1.0f else 0.0f
    }

    fun playSwordSlash() = triggerSfx(SfxKind.SWORD_SLASH, 0.16)
    fun playParryClang() = triggerSfx(SfxKind.PARRY_CLANG, 0.28)
    fun playMagnetHum() {
        if (sfxVoices.none { it.kind == SfxKind.MAGNET_HUM }) {
            triggerSfx(SfxKind.MAGNET_HUM, 0.22)
        }
    }
    fun playBridgeShimmer() = triggerSfx(SfxKind.BRIDGE_SHIMMER, 0.34)
    fun playKeyUnlockChime() = triggerSfx(SfxKind.KEY_UNLOCK, 0.52)
    fun playBatScreech() = triggerSfx(SfxKind.BAT_SCREECH, 0.24)
    fun playDragonRoar() = triggerSfx(SfxKind.DRAGON_ROAR, 0.36)
    fun playChaliceFanfare() = triggerSfx(SfxKind.CHALICE_FANFARE, 1.35)
    fun playBossShatter() = triggerSfx(SfxKind.BOSS_SHATTER, 0.62)
    fun playReflectBolt() = triggerSfx(SfxKind.REFLECT_BOLT, 0.26)

    private fun triggerSfx(kind: SfxKind, durationSec: Double) {
        if (!initialized.get() || masterVolume <= 0.001f) return
        if (sfxVoices.size < 10) {
            sfxVoices.add(SfxVoice(kind = kind, durationSec = durationSec))
        }
    }

    private fun startSynthThread() {
        running.set(true)
        audioThread = Thread {
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(CHUNK_SAMPLES * 4)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                audioTrack = track
                track.play()

                val pcm = ShortArray(CHUNK_SAMPLES)
                val dt = 1.0 / SAMPLE_RATE

                while (running.get()) {
                    val vol = masterVolume
                    val playMusic = musicActive
                    val isBoss = bossMusicActive
                    val samplesPerSixteenth = (if (isBoss) BOSS_SIXTEENTH_SEC else SIXTEENTH_SEC) * SAMPLE_RATE

                    for (i in 0 until CHUNK_SAMPLES) {
                        var mix = 0.0

                        // Smoothly crossfade driving synth-percussion combat layer
                        val targetMix = if (isBoss) 1.0f else targetCombatMix
                        currentCombatMix += (targetMix - currentCombatMix) * 0.00025f

                        if (playMusic && vol > 0.001f) {
                            stepSampleCounter += 1.0
                            if (stepSampleCounter >= samplesPerSixteenth) {
                                stepSampleCounter -= samplesPerSixteenth
                                triggerMusicStep(currentStep, isBoss)
                                currentStep = (currentStep + 1) % HARPSICHORD_NOTES.size
                            }
                            mix += renderMusicSample(dt, isBoss)
                        }

                        if (vol > 0.001f && sfxVoices.isNotEmpty()) {
                            mix += renderSfxSample(dt)
                        }

                        val scaled = (mix * vol * 0.55).coerceIn(-0.98, 0.98)
                        pcm[i] = (scaled * Short.MAX_VALUE).toInt().toShort()
                    }

                    track.write(pcm, 0, CHUNK_SAMPLES)
                }
            } catch (_: Throwable) {
                // Gracefully degrade on headless/unit-test environments without audio hardware
            } finally {
                runCatching {
                    audioTrack?.stop()
                    audioTrack?.release()
                }
                audioTrack = null
            }
        }.apply {
            name = "AdventureSynthEngine"
            isDaemon = true
            start()
        }
    }

    private fun triggerMusicStep(step: Int, isBoss: Boolean) {
        val melody = if (isBoss) BOSS_HARPSICHORD_NOTES else HARPSICHORD_NOTES
        val roots = if (isBoss) BOSS_BASS_ROOTS else BASS_ROOTS

        // Medieval harpsichord plucked arpeggio on every 16th note (sharper accents in Boss stem)
        harpFreq = melody[step % melody.size]
        harpEnv = if (isBoss) {
            if (step % 2 == 0) 1.0 else 0.78
        } else {
            if (step % 4 == 0) 0.95 else 0.68
        }

        // Analog pulse bassline on 8th notes with octave jump
        if (step % 2 == 0 || isBoss) {
            val root = roots[(step / 8) % roots.size]
            bassFreq = if ((step / 2) % 2 == 1) root * 2.0 else root
            bassEnv = if (isBoss) 0.98 else 0.9
        }

        // Dynamic synth-percussion layer (double-kick intensity during Boss fight)
        val stepInBar = step % 16
        if (stepInBar == 0 || stepInBar == 6 || stepInBar == 8 || stepInBar == 14 || (isBoss && stepInBar == 10)) {
            kickEnv = 1.0
            kickPhase = 0.0
        }
        if (stepInBar == 4 || stepInBar == 12) {
            snareEnv = 1.0
        }
        if (stepInBar % 2 == 1 || isBoss) {
            hatEnv = if (isBoss) 0.85 else 0.75
        }
    }

    private fun renderMusicSample(dt: Double, isBoss: Boolean): Double {
        // Harpsichord: bright sawtooth + triangle harmonic blend with crisp pluck decay
        harpPhase = (harpPhase + harpFreq * dt) % 1.0
        val saw = 2.0 * harpPhase - 1.0
        val harp2 = sin(TWO_PI * ((harpPhase * 2.0) % 1.0))
        val harp3 = if (isBoss) sin(TWO_PI * ((harpPhase * 3.0) % 1.0)) * 0.25 else 0.0
        val harpsichord = (saw * 0.55 + harp2 * 0.45 + harp3) * harpEnv * (if (isBoss) 0.24 else 0.20)
        harpEnv *= if (isBoss) 0.9985 else 0.9982

        // Analog pulse bassline (30% duty cycle square + gothic organ sub in boss stem)
        bassPhase = (bassPhase + bassFreq * dt) % 1.0
        val pulse = if (bassPhase < 0.30) 1.0 else -1.0
        val sub = sin(TWO_PI * bassPhase)
        val bass = (pulse * 0.58 + sub * 0.42) * bassEnv * (if (isBoss) 0.28 else 0.24)
        bassEnv *= 0.9991

        var perc = 0.0
        if (currentCombatMix > 0.01f) {
            // Punchy synthwave kick (pitch drop 150Hz -> 42Hz)
            if (kickEnv > 0.005) {
                val kickFreq = 42.0 + 115.0 * kickEnv * kickEnv
                kickPhase = (kickPhase + kickFreq * dt) % 1.0
                perc += sin(TWO_PI * kickPhase) * kickEnv * 0.46
                kickEnv *= 0.9972
            }
            // Crisp gated noise snare
            if (snareEnv > 0.005) {
                val noise = Random.nextDouble(-1.0, 1.0)
                perc += noise * snareEnv * 0.28
                snareEnv *= 0.9965
            }
            // Tight 16th hi-hat
            if (hatEnv > 0.005) {
                val noise = Random.nextDouble(-1.0, 1.0)
                perc += noise * hatEnv * 0.14
                hatEnv *= 0.991
            }
            perc *= currentCombatMix
        }

        return harpsichord + bass + perc
    }

    private fun renderSfxSample(dt: Double): Double {
        var total = 0.0
        val iter = sfxVoices.iterator()
        while (iter.hasNext()) {
            val v = iter.next()
            v.elapsedSec += dt
            if (v.elapsedSec >= v.durationSec) {
                sfxVoices.remove(v)
                continue
            }
            val t = v.elapsedSec / v.durationSec
            val env = (1.0 - t)

            val sample = when (v.kind) {
                SfxKind.SWORD_SLASH -> {
                    val freq = 980.0 - 680.0 * t
                    v.phase = (v.phase + freq * dt) % 1.0
                    val sweep = (2.0 * v.phase - 1.0) * 0.45 + Random.nextDouble(-0.5, 0.5) * 0.55
                    sweep * env * env * 0.55
                }

                SfxKind.PARRY_CLANG -> {
                    // Metallic FM clang
                    val carrier = 720.0 + 180.0 * exp(-t * 10.0)
                    val mod = 1143.0
                    v.phase = (v.phase + carrier * dt) % 1.0
                    v.phase2 = (v.phase2 + mod * dt) % 1.0
                    val fm = sin(TWO_PI * v.phase + 3.2 * env * sin(TWO_PI * v.phase2))
                    fm * exp(-t * 5.5) * 0.62
                }

                SfxKind.MAGNET_HUM -> {
                    val freq = 185.0 + 42.0 * sin(t * TWO_PI * 3.0)
                    v.phase = (v.phase + freq * dt) % 1.0
                    val tri = 4.0 * kotlin.math.abs(v.phase - 0.5) - 1.0
                    tri * sin(t * PI) * 0.34
                }

                SfxKind.BRIDGE_SHIMMER -> {
                    val stepIdx = (t * 5.0).toInt().coerceIn(0, 4)
                    val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.51)
                    v.phase = (v.phase + notes[stepIdx] * dt) % 1.0
                    sin(TWO_PI * v.phase) * env * 0.45
                }

                SfxKind.KEY_UNLOCK -> {
                    val stepIdx = (t * 4.0).toInt().coerceIn(0, 3)
                    val notes = doubleArrayOf(587.33, 739.99, 880.00, 1174.66)
                    v.phase = (v.phase + notes[stepIdx] * dt) % 1.0
                    val bell = sin(TWO_PI * v.phase) * 0.7 + sin(TWO_PI * ((v.phase * 2.0) % 1.0)) * 0.3
                    bell * exp(-((t * 4.0) % 1.0) * 3.0) * 0.58
                }

                SfxKind.BAT_SCREECH -> {
                    val freq = 1480.0 - 840.0 * t + 140.0 * sin(t * TWO_PI * 9.0)
                    v.phase = (v.phase + freq * dt) % 1.0
                    val sq = if (v.phase < 0.5) 1.0 else -1.0
                    sq * env * 0.34
                }

                SfxKind.DRAGON_ROAR -> {
                    val freq = 138.0 - 64.0 * t + 18.0 * sin(t * TWO_PI * 12.0)
                    v.phase = (v.phase + freq * dt) % 1.0
                    val growl = (2.0 * v.phase - 1.0) * 0.65 + Random.nextDouble(-1.0, 1.0) * 0.35
                    growl * env * 0.52
                }

                SfxKind.CHALICE_FANFARE -> {
                    val notes = doubleArrayOf(587.33, 739.99, 880.00, 1174.66, 987.77, 1174.66)
                    val idx = (t * notes.size).toInt().coerceIn(0, notes.lastIndex)
                    v.phase = (v.phase + notes[idx] * dt) % 1.0
                    val bright = (if (v.phase < 0.4) 0.55 else -0.55) + sin(TWO_PI * v.phase) * 0.45
                    bright * (1.0 - t * 0.45) * 0.55
                }

                SfxKind.BOSS_SHATTER -> {
                    val carrier = 1120.0 - 820.0 * t
                    val mod = 1690.0 + 380.0 * sin(t * TWO_PI * 14.0)
                    v.phase = (v.phase + carrier * dt) % 1.0
                    v.phase2 = (v.phase2 + mod * dt) % 1.0
                    val crystalline = sin(TWO_PI * v.phase + 4.0 * env * sin(TWO_PI * v.phase2))
                    val burst = Random.nextDouble(-0.85, 0.85) * exp(-t * 6.0)
                    (crystalline * 0.65 + burst * 0.35) * env * 0.68
                }

                SfxKind.REFLECT_BOLT -> {
                    val freq = 360.0 + 1140.0 * t
                    v.phase = (v.phase + freq * dt) % 1.0
                    v.phase2 = (v.phase2 + (freq * 1.5) * dt) % 1.0
                    val zap = (if (v.phase < 0.45) 0.6 else -0.6) + sin(TWO_PI * v.phase2) * 0.4
                    zap * (1.0 - t * 0.55) * 0.58
                }
            }

            total += sample
        }
        return total
    }

    fun release() {
        running.set(false)
        initialized.set(false)
        audioThread?.interrupt()
        audioThread = null
    }
}
