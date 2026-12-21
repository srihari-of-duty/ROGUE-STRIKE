package com.example.engine

import android.media.AudioAttributes
import android.media.SoundPool
import com.example.model.WeaponId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-jank, low-latency procedural SoundPool audio engine.
 * Synthesizes firearm foley, healing stim, countdown beeps, and Champions fanfare once into
 * cached WAV files and plays them via SoundPool (max 8 concurrent streams, zero per-shot allocations).
 */
class SoundEngine(private val cacheDir: File? = null) {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var released = false

    private val loadedSoundIds = ConcurrentHashMap.newKeySet<Int>()
    private val soundPool: SoundPool? = try {
        SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
            .also { pool ->
                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) loadedSoundIds.add(sampleId)
                }
            }
    } catch (_: Exception) {
        null
    }

    @Volatile private var pistolId = 0
    @Volatile private var smgId = 0
    @Volatile private var rifleId = 0
    @Volatile private var sniperId = 0
    @Volatile private var dryClickId = 0
    @Volatile private var reloadId = 0
    @Volatile private var hitBodyId = 0
    @Volatile private var hitHeadId = 0
    @Volatile private var incomingImpactId = 0
    @Volatile private var heartbeatId = 0
    @Volatile private var healId = 0
    @Volatile private var tickId = 0
    @Volatile private var tickHighId = 0
    @Volatile private var championsId = 0
    @Volatile private var uiClickId = 0
    @Volatile private var equipId = 0
    @Volatile private var sfxMuted = false

    init {
        if (soundPool != null && cacheDir != null) {
            scope.launch {
                val sfxDir = File(cacheDir, "ironsight_sfx").apply { mkdirs() }
                if (released) return@launch
                pistolId = loadOrSynth(sfxDir, "pistol_v1.wav") {
                    synthGunshot(durationMs = 170, boomFreq = 190.0, snapDecay = 22.0, noiseGain = 0.85)
                }
                smgId = loadOrSynth(sfxDir, "smg_v1.wav") {
                    synthGunshot(durationMs = 115, boomFreq = 260.0, snapDecay = 34.0, noiseGain = 0.45)
                }
                rifleId = loadOrSynth(sfxDir, "rifle_v1.wav") {
                    synthGunshot(durationMs = 240, boomFreq = 140.0, snapDecay = 16.0, noiseGain = 0.95)
                }
                sniperId = loadOrSynth(sfxDir, "sniper_v1.wav") {
                    synthGunshot(durationMs = 420, boomFreq = 82.0, snapDecay = 8.5, noiseGain = 1.0)
                }
                dryClickId = loadOrSynth(sfxDir, "dry_v1.wav") { synthClick(freq = 1650.0, durationMs = 38) }
                reloadId = loadOrSynth(sfxDir, "reload_v1.wav") { synthReload() }
                hitBodyId = loadOrSynth(sfxDir, "hit_body_v1.wav") { synthHitMarker(headshot = false) }
                hitHeadId = loadOrSynth(sfxDir, "hit_head_v1.wav") { synthHitMarker(headshot = true) }
                incomingImpactId = loadOrSynth(sfxDir, "incoming_v1.wav") { synthIncomingDamage() }
                heartbeatId = loadOrSynth(sfxDir, "heartbeat_v1.wav") { synthHeartbeat() }
                healId = loadOrSynth(sfxDir, "heal_v1.wav") { synthHealStim() }
                tickId = loadOrSynth(sfxDir, "tick_v1.wav") { synthCountdownTick(high = false) }
                tickHighId = loadOrSynth(sfxDir, "tick_go_v1.wav") { synthCountdownTick(high = true) }
                championsId = loadOrSynth(sfxDir, "champions_v1.wav") { synthChampionsChord() }
                uiClickId = loadOrSynth(sfxDir, "ui_click_v1.wav") { synthClick(freq = 1280.0, durationMs = 28) }
                equipId = loadOrSynth(sfxDir, "equip_v1.wav") { synthClick(freq = 640.0, durationMs = 90) }
            }
        }
    }

    private fun loadOrSynth(dir: File, name: String, generator: () -> ShortArray): Int {
        val pool = soundPool ?: return 0
        if (released) return 0
        return try {
            val file = File(dir, name)
            if (!file.exists() || file.length() <= 44L) {
                writeWav(file, generator())
            }
            if (released) 0 else pool.load(file.absolutePath, 1)
        } catch (_: Exception) {
            0
        }
    }

    private fun play(soundId: Int, volume: Float) {
        if (released || sfxMuted || soundId == 0 || !loadedSoundIds.contains(soundId)) return
        try {
            soundPool?.play(soundId, volume, volume, 1, 0, 1.0f)
        } catch (_: Exception) {
        }
    }

    fun setMuted(muted: Boolean) {
        sfxMuted = muted
    }

    fun isMuted(): Boolean = sfxMuted

    fun playGunshot(weapon: WeaponId) {
        val id = when (weapon) {
            WeaponId.M9 -> pistolId
            WeaponId.MP5K -> smgId
            WeaponId.M4A1 -> rifleId
            WeaponId.SR25 -> sniperId
        }
        play(id, 0.92f)
    }

    fun playDryFire() = play(dryClickId, 0.6f)
    fun playReload() = play(reloadId, 0.72f)
    fun playHitMarker(headshot: Boolean) = play(if (headshot) hitHeadId else hitBodyId, if (headshot) 0.88f else 0.72f)
    fun playIncomingHit() = play(incomingImpactId, 0.92f)
    fun playHeartbeat() = play(heartbeatId, 0.58f)
    fun playHeal() = play(healId, 0.84f)
    fun playCountdownTick(go: Boolean = false) = play(if (go) tickHighId else tickId, 0.84f)
    fun playChampions() = play(championsId, 0.88f)
    fun playUiClick() = play(uiClickId, 0.45f)
    fun playEquip() = play(equipId, 0.65f)

    fun release() {
        if (released) return
        released = true
        scope.cancel()
        loadedSoundIds.clear()
        try {
            soundPool?.release()
        } catch (_: Exception) {
        }
    }

    private fun writeWav(file: File, pcm: ShortArray) {
        val dataSize = pcm.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2) // Byte rate
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        val pcmBytes = ByteArray(dataSize)
        ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(pcm)

        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcmBytes)
        }
    }

    private fun synthGunshot(durationMs: Int, boomFreq: Double, snapDecay: Double, noiseGain: Double): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        var lastNoise = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val white = Random.nextDouble(-1.0, 1.0)
            lastNoise = lastNoise * 0.35 + white * 0.65
            val bodyPitch = boomFreq * (0.45 + 0.55 * exp(-t * 28.0))
            val boom = sin(2.0 * PI * bodyPitch * t) * exp(-t * snapDecay * 0.55) * 0.9
            val crack = lastNoise * exp(-t * snapDecay) * noiseGain
            out[i] = (((boom + crack) * 0.85).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthClick(freq: Double, durationMs: Int): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val s = (sin(2.0 * PI * freq * t) * 0.6 + Random.nextDouble(-0.4, 0.4)) * exp(-t * 95.0)
            out[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthReload(): ShortArray {
        val count = (sampleRate * 460) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            var s = 0.0
            if (t in 0.0..0.06) s += (Random.nextDouble(-0.6, 0.6) + sin(2 * PI * 920 * t) * 0.4) * exp(-t * 60.0)
            if (t in 0.19..0.26) {
                val dt = t - 0.19
                s += (Random.nextDouble(-0.7, 0.7) + sin(2 * PI * 1450 * dt) * 0.5) * exp(-dt * 55.0)
            }
            if (t in 0.34..0.44) {
                val dt = t - 0.34
                s += (Random.nextDouble(-0.5, 0.5) + sin(2 * PI * 680 * dt) * 0.6) * exp(-dt * 38.0)
            }
            out[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthHitMarker(headshot: Boolean): ShortArray {
        val count = (sampleRate * (if (headshot) 180 else 75)) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val s = if (headshot) {
                (sin(2 * PI * 2180 * t) * 0.65 + sin(2 * PI * 3290 * t) * 0.35) * exp(-t * 20.0)
            } else {
                (sin(2 * PI * 1120 * t) * 0.55 + Random.nextDouble(-0.35, 0.35)) * exp(-t * 55.0)
            }
            out[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthIncomingDamage(): ShortArray {
        val count = (sampleRate * 260) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val thud = sin(2 * PI * (120.0 * exp(-t * 6.0) + 42.0) * t) * exp(-t * 14.0) * 0.9
            val sting = Random.nextDouble(-0.5, 0.5) * exp(-t * 28.0)
            out[i] = ((thud + sting).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthHeartbeat(): ShortArray {
        val count = (sampleRate * 420) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            var s = 0.0
            if (t in 0.0..0.14) s += sin(2 * PI * 54.0 * t) * exp(-t * 24.0) * 0.85
            if (t in 0.21..0.38) {
                val dt = t - 0.21
                s += sin(2 * PI * 48.0 * dt) * exp(-dt * 22.0) * 0.65
            }
            out[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthHealStim(): ShortArray {
        val count = (sampleRate * 540) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val hiss = Random.nextDouble(-0.35, 0.35) * exp(-t * 12.0)
            val sweepFreq = 440.0 + t * 1120.0
            val chime = (sin(2 * PI * sweepFreq * t) * 0.45 + sin(2 * PI * (sweepFreq * 1.5) * t) * 0.25) * exp(-t * 3.8)
            out[i] = ((hiss + chime).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthCountdownTick(high: Boolean): ShortArray {
        val count = (sampleRate * (if (high) 380 else 150)) / 1000
        val out = ShortArray(count)
        val freq = if (high) 980.0 else 580.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val s = if (high) {
                (sin(2 * PI * freq * t) * 0.55 + sin(2 * PI * 1470 * t) * 0.35 + sin(2 * PI * 110 * t) * 0.45) * exp(-t * 5.2)
            } else {
                sin(2 * PI * freq * t) * exp(-t * 18.0) * 0.7
            }
            out[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthChampionsChord(): ShortArray {
        val count = (sampleRate * 820) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 2.4)
            val s = (sin(2 * PI * 523.25 * t) * 0.35 +
                sin(2 * PI * 659.25 * t) * 0.30 +
                sin(2 * PI * 783.99 * t) * 0.30 +
                sin(2 * PI * 1046.5 * t) * 0.25) * env
            out[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}
