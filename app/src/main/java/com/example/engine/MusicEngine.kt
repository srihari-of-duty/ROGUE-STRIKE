package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Distinct procedural game soundtracks for every independent screen / state.
 */
enum class GameTrack(val bpm: Int, val bars: Int, val loop: Boolean, val gain: Float) {
    NONE(0, 0, false, 0f),
    INTRO(110, 4, false, 0.72f),        // Animated logo + "provide by HARRY DRACO" cinematic reveal
    AUTH(88, 4, true, 0.34f),           // Atmospheric dark tactical tension pad
    LOBBY(124, 4, true, 0.38f),         // Driving esports main menu beat & synth arp
    GUNSMITH(102, 4, true, 0.34f),      // Industrial blueprint workshop groove
    PROFILE(108, 4, true, 0.34f),       // Heroic career synth pulse
    RANKING(118, 4, true, 0.38f),       // Competitive arena anthem
    WAITING(96, 4, true, 0.36f),        // Pre-match radar heartbeat tension
    SYNC_CHECK(136, 4, true, 0.44f),    // Escalating 10-second pre-match buildup
    COMBAT(142, 4, true, 0.32f),        // High-adrenaline tactical combat pulse (low under gunshots)
    CHAMPIONS(116, 4, true, 0.48f)      // Triumphant victory anthem
}

/**
 * Procedural looping game soundtrack engine.
 * Synthesizes compact 16-bit PCM loops per state on Dispatchers.IO and caches them in memory
 * so switching screens transitions cleanly with zero external audio assets and zero leaks.
 */
class MusicEngine {
    private val sampleRate = 16000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cache = ConcurrentHashMap<GameTrack, ShortArray>()

    @Volatile private var currentTrack: GameTrack = GameTrack.NONE
    @Volatile private var muted: Boolean = false
    @Volatile private var appPaused: Boolean = false
    @Volatile private var released: Boolean = false

    private var playJob: Job? = null
    @Volatile private var activeAudioTrack: AudioTrack? = null

    fun setTrack(track: GameTrack) {
        if (released || currentTrack == track) return
        currentTrack = track
        restartPlayback()
    }

    fun setMuted(isMuted: Boolean) {
        if (released || muted == isMuted) return
        muted = isMuted
        if (muted) stopPlayback() else restartPlayback()
    }

    fun isMuted(): Boolean = muted

    fun setAppPaused(paused: Boolean) {
        if (released || appPaused == paused) return
        appPaused = paused
        if (paused) stopPlayback() else restartPlayback()
    }

    fun release() {
        if (released) return
        released = true
        stopPlayback()
        scope.cancel()
        cache.clear()
    }

    private fun stopPlayback() {
        playJob?.cancel()
        playJob = null
        val old = activeAudioTrack
        activeAudioTrack = null
        try {
            old?.pause()
            old?.flush()
            old?.release()
        } catch (_: Exception) {
        }
    }

    private fun restartPlayback() {
        stopPlayback()
        val track = currentTrack
        if (released || muted || appPaused || track == GameTrack.NONE) return

        playJob = scope.launch {
            try {
                val pcm = cache.getOrPut(track) { synthTrack(track) }
                if (!isActive || released || currentTrack != track || muted || appPaused) return@launch

                val audioTrack = AudioTrack.Builder()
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
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                audioTrack.write(pcm, 0, pcm.size)
                audioTrack.setVolume(track.gain)
                if (track.loop) {
                    audioTrack.setLoopPoints(0, pcm.size, -1)
                }
                if (!isActive || released || currentTrack != track || muted || appPaused) {
                    audioTrack.release()
                    return@launch
                }
                activeAudioTrack = audioTrack
                audioTrack.play()
            } catch (_: Exception) {
            }
        }
    }

    private fun synthTrack(track: GameTrack): ShortArray = when (track) {
        GameTrack.INTRO -> synthIntroReveal()
        GameTrack.AUTH -> synthLoop(track.bpm, track.bars, rootNotes = doubleArrayOf(55.0, 55.0, 49.0, 51.91), arp = doubleArrayOf(220.0, 261.63, 329.63, 261.63), style = "PAD")
        GameTrack.LOBBY -> synthLoop(track.bpm, track.bars, rootNotes = doubleArrayOf(55.0, 65.41, 49.0, 61.74), arp = doubleArrayOf(220.0, 261.63, 329.63, 440.0, 392.0, 329.63), style = "ESPORTS")
        GameTrack.GUNSMITH -> synthLoop(track.bpm, track.bars, rootNotes = doubleArrayOf(61.74, 61.74, 55.0, 49.0), arp = doubleArrayOf(246.94, 293.66, 369.99, 293.66), style = "TECH")
        GameTrack.PROFILE -> synthLoop(track.bpm, track.bars, rootNotes = doubleArrayOf(65.41, 73.42, 82.41, 73.42), arp = doubleArrayOf(261.63, 329.63, 392.0, 523.25), style = "HEROIC")
        GameTrack.RANKING -> synthLoop(track.bpm, track.bars, rootNotes = doubleArrayOf(58.27, 65.41, 73.42, 87.31), arp = doubleArrayOf(233.08, 293.66, 349.23, 466.16), style = "ARENA")
        GameTrack.WAITING -> synthLoop(track.bpm, track.bars, rootNotes = doubleArrayOf(55.0, 55.0, 51.91, 55.0), arp = doubleArrayOf(440.0, 0.0, 392.0, 0.0), style = "SONAR")
        GameTrack.SYNC_CHECK -> synthLoop(track.bpm, track.bars, rootNotes = doubleArrayOf(55.0, 58.27, 61.74, 65.41), arp = doubleArrayOf(440.0, 523.25, 659.25, 880.0), style = "BUILD")
        GameTrack.COMBAT -> synthLoop(track.bpm, track.bars, rootNotes = doubleArrayOf(55.0, 55.0, 49.0, 61.74), arp = doubleArrayOf(220.0, 220.0, 261.63, 220.0, 329.63, 293.66), style = "COMBAT")
        GameTrack.CHAMPIONS -> synthLoop(track.bpm, track.bars, rootNotes = doubleArrayOf(65.41, 73.42, 82.41, 98.0), arp = doubleArrayOf(523.25, 659.25, 783.99, 1046.5), style = "VICTORY")
        GameTrack.NONE -> ShortArray(0)
    }

    /**
     * Dramatic ~4.6-second cinematic intro:
     * 0.0–1.8s: Deep rising synth tension & metallic logo slam
     * 1.9–2.6s: Bass boom drop + bright shimmer on "provide by HARRY DRACO" reveal
     * 2.6–4.6s: Warm heroic sustained brass chord tail
     */
    private fun synthIntroReveal(): ShortArray {
        val durationSec = 4.6
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        val rng = Random(42)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            var s = 0.0

            // Rising sub tension into logo lock (0..1.8s)
            if (t < 1.8) {
                val p = t / 1.8
                val riserFreq = 65.0 + p * p * 180.0
                s += sin(2 * PI * riserFreq * t) * 0.25 * p
                s += (rng.nextDouble(-1.0, 1.0) * 0.14 * p * p)
            }
            // Cinematic metallic slam on Logo appear (~0.45s)
            if (t >= 0.45) {
                val dt = t - 0.45
                s += sin(2 * PI * (110.0 * exp(-dt * 7.0) + 38.0) * dt) * exp(-dt * 3.8) * 0.72
                s += sin(2 * PI * 440.0 * dt) * exp(-dt * 12.0) * 0.24
            }
            // Big trailer bass drop + brass chord on "provide by HARRY DRACO" (~1.95s)
            if (t >= 1.95) {
                val dt = t - 1.95
                val subDrop = sin(2 * PI * (135.0 * exp(-dt * 5.0) + 42.0) * dt) * exp(-dt * 2.2) * 0.78
                val env = (1.0 - exp(-dt * 14.0)) * exp(-dt * 0.95)
                val chord = (sin(2 * PI * 110.0 * dt) * 0.30 +
                    sin(2 * PI * 164.81 * dt) * 0.24 +
                    sin(2 * PI * 220.0 * dt) * 0.22 +
                    sin(2 * PI * 329.63 * dt) * 0.18 +
                    sin(2 * PI * 440.0 * dt) * 0.12) * env
                val shimmer = (rng.nextDouble(-0.25, 0.25) * exp(-dt * 9.0))
                s += subDrop + chord + shimmer
            }

            out[i] = ((s * 0.78).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthLoop(
        bpm: Int,
        bars: Int,
        rootNotes: DoubleArray,
        arp: DoubleArray,
        style: String
    ): ShortArray {
        val beatSec = 60.0 / bpm
        val totalBeats = bars * 4
        val durationSec = totalBeats * beatSec
        val count = (sampleRate * durationSec).toInt()
        val out = ShortArray(count)
        val rng = Random(style.hashCode())
        val stepSec = beatSec / 2.0 // Eighth notes

        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val beatIdx = (t / beatSec).toInt()
            val beatPos = t - beatIdx * beatSec
            val barIdx = (beatIdx / 4) % rootNotes.size
            val root = rootNotes[barIdx]
            val stepIdx = (t / stepSec).toInt()
            val stepPos = t - stepIdx * stepSec

            var s = 0.0

            // Warm dark pad / bassline foundation
            val padGain = if (style == "PAD") 0.34 else 0.20
            val bassEnv = when (style) {
                "ESPORTS", "COMBAT", "ARENA", "BUILD" -> exp(-stepPos * 6.5)
                "PAD", "SONAR" -> 0.85
                else -> 0.55 + 0.45 * exp(-stepPos * 4.0)
            }
            s += (sin(2 * PI * root * t) * 0.75 + sin(2 * PI * root * 2.0 * t) * 0.25) * bassEnv * padGain
            s += sin(2 * PI * (root * 1.5) * t) * 0.09 // Fifth drone harmony

            // Kick drum pulse
            val hasKick = when (style) {
                "PAD" -> beatIdx % 4 == 0
                "SONAR" -> beatIdx % 2 == 0
                "COMBAT", "BUILD" -> true
                "ESPORTS", "ARENA", "VICTORY" -> beatIdx % 2 == 0 || beatIdx % 4 == 3
                else -> beatIdx % 2 == 0
            }
            if (hasKick && beatPos < 0.22) {
                val kickFreq = 135.0 * exp(-beatPos * 24.0) + 42.0
                s += sin(2 * PI * kickFreq * beatPos) * exp(-beatPos * 14.0) * (if (style == "COMBAT" || style == "BUILD") 0.52 else 0.38)
            }

            // Crisp hi-hat tick
            if (style != "PAD" && style != "SONAR" && stepPos < 0.045) {
                val hatVol = if (stepIdx % 2 == 1) 0.14 else 0.06
                s += rng.nextDouble(-1.0, 1.0) * exp(-stepPos * 90.0) * hatVol
            }

            // Snare on beats 2 & 4 for energetic tracks
            if ((style == "ESPORTS" || style == "COMBAT" || style == "ARENA" || style == "BUILD") &&
                beatIdx % 2 == 1 && beatPos < 0.12
            ) {
                s += (rng.nextDouble(-0.7, 0.7) * exp(-beatPos * 28.0) + sin(2 * PI * 185 * beatPos) * exp(-beatPos * 35.0) * 0.35) * 0.26
            }

            // Melodic synth arpeggio / sonar ping
            val arpNote = arp[stepIdx % arp.size]
            if (arpNote > 0.0) {
                val arpGain = when (style) {
                    "VICTORY" -> 0.22
                    "SONAR" -> 0.18
                    "ESPORTS", "ARENA", "HEROIC" -> 0.16
                    else -> 0.11
                }
                val arpDecay = if (style == "SONAR") 5.5 else if (style == "COMBAT") 13.0 else 9.0
                val wave = sin(2 * PI * arpNote * t) * 0.72 + sin(2 * PI * (arpNote * 2.0) * t) * 0.28
                s += wave * exp(-stepPos * arpDecay) * arpGain
            }

            // Subtle crossfade envelope at loop boundaries to prevent clicks
            val edgeFade = minOf(1.0, i / 200.0, (count - 1 - i) / 200.0)
            out[i] = ((s * 0.82 * edgeFade).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
