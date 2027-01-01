package com.classical.clone.service

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.annotation.RequiresApi
import android.util.Log
import androidx.media3.common.C

data class DspConfig(
    val eqEnabled: Boolean = false,
    val eqBandsDb: List<Float> = List(10) { 0f },
    val soundCheckEnabled: Boolean = false,
)

object EqPresets {
    val BAND_LABELS = listOf("32", "64", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
    val BAND_CUTOFF_HZ = floatArrayOf(
        45f, 90f, 180f, 355f, 710f, 1400f, 2800f, 5600f, 11200f, 20000f,
    )

    val ALL: LinkedHashMap<String, List<Float>> = linkedMapOf(
        "Flat" to listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        "Classical" to listOf(3.5f, 2.5f, 1.5f, 0.5f, -0.5f, -0.5f, 0.5f, 2.0f, 3.0f, 3.5f),
        "Acoustic" to listOf(2.5f, 2.0f, 1.5f, 0.5f, 1.5f, 1.5f, 2.5f, 3.0f, 2.5f, 1.5f),
        "Vocal" to listOf(-2.0f, -1.5f, -0.5f, 1.5f, 3.5f, 4.0f, 3.0f, 1.5f, 0.5f, -0.5f),
        "Bass Boost" to listOf(5.5f, 4.5f, 3.5f, 1.5f, 0.5f, 0f, 0f, 0f, 0.5f, 0.5f),
        "Treble Boost" to listOf(0f, 0f, 0f, 0f, 0.5f, 1.5f, 3.0f, 4.5f, 5.5f, 5.5f),
        "Late Night" to listOf(3.0f, 2.5f, 1.5f, 0.5f, 0f, 0.5f, 1.0f, 1.5f, 2.0f, 1.5f),
        "Jazz" to listOf(3.0f, 2.0f, 1.0f, 1.5f, -1.0f, -1.0f, 0.5f, 1.5f, 2.5f, 3.0f),
        "Rock" to listOf(4.0f, 3.0f, 2.0f, 0.5f, -1.0f, -0.5f, 1.5f, 3.0f, 3.5f, 4.0f),
    )

    fun bandsFor(name: String): List<Float> = ALL[name] ?: List(10) { 0f }
}

/**
 * Bit-perfect neutral DSP controller for 10-band EQ and Sound Check loudness leveling.
 * Strictly releases all Android AudioEffects when both EQ and Sound Check are disabled
 * so the PCM pipeline remains completely untouched by default.
 */
class AudioDspController {
    companion object {
        private const val TAG = "AudioDspController"
    }

    private var currentSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEq: Equalizer? = null
    private var legacyLoudness: LoudnessEnhancer? = null

    @Synchronized
    fun apply(audioSessionId: Int, config: DspConfig) {
        if (!config.eqEnabled && !config.soundCheckEnabled) {
            release()
            return
        }
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) {
            return
        }

        if (currentSessionId != audioSessionId) {
            release()
            currentSessionId = audioSessionId
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            applyDynamicsProcessing(audioSessionId, config)
        } else {
            applyLegacyEffects(audioSessionId, config)
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun applyDynamicsProcessing(audioSessionId: Int, config: DspConfig) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        runCatching {
            val dp = dynamicsProcessing ?: run {
                val cfg = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    2,
                    false, 0,
                    false, 0,
                    true, 10,
                    true,
                ).build()
                DynamicsProcessing(0, audioSessionId, cfg).also {
                    dynamicsProcessing = it
                    Log.i(TAG, "Attached 10-band DynamicsProcessing on session=$audioSessionId")
                }
            }

            val bands = if (config.eqBandsDb.size == 10) config.eqBandsDb else List(10) { 0f }
            val eq = DynamicsProcessing.Eq(true, config.eqEnabled, 10)
            for (i in 0 until 10) {
                val gain = if (config.eqEnabled) bands[i].coerceIn(-12f, 12f) else 0f
                val band = DynamicsProcessing.EqBand(true, EqPresets.BAND_CUTOFF_HZ[i], gain)
                eq.setBand(i, band)
            }
            dp.setPostEqAllChannelsTo(eq)

            // Prevent clipping when EQ boosts are high, and apply gentle leveling for Sound Check
            val maxBoost = if (config.eqEnabled) (bands.maxOrNull() ?: 0f).coerceAtLeast(0f) else 0f
            val headroomCut = if (maxBoost > 2f) -(maxBoost - 2f) * 0.65f else 0f
            val soundCheckGain = if (config.soundCheckEnabled) 2.5f else 0f
            dp.setInputGainAllChannelsTo((soundCheckGain + headroomCut).coerceIn(-10f, 4f))

            val limiter = DynamicsProcessing.Limiter(
                true,
                config.soundCheckEnabled || maxBoost > 2f,
                0,
                5f,
                80f,
                if (config.soundCheckEnabled) 4.0f else 10.0f,
                if (config.soundCheckEnabled) -2.0f else -0.5f,
                0f,
            )
            dp.setLimiterAllChannelsTo(limiter)
            dp.enabled = true
        }.onFailure {
            Log.w(TAG, "DynamicsProcessing apply failed: ${it.message}")
            release()
        }
    }

    private fun applyLegacyEffects(audioSessionId: Int, config: DspConfig) {
        runCatching {
            if (config.eqEnabled) {
                val eq = legacyEq ?: Equalizer(0, audioSessionId).also { legacyEq = it }
                val numBands = eq.numberOfBands.toInt().coerceAtLeast(1)
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                val bands = if (config.eqBandsDb.size == 10) config.eqBandsDb else List(10) { 0f }
                for (b in 0 until numBands) {
                    val mappedIdx = ((b.toFloat() / numBands) * 10f).toInt().coerceIn(0, 9)
                    val mb = (bands[mappedIdx] * 100f).toInt().coerceIn(minMb, maxMb).toShort()
                    eq.setBandLevel(b.toShort(), mb)
                }
                eq.enabled = true
            } else {
                legacyEq?.let { runCatching { it.enabled = false; it.release() } }
                legacyEq = null
            }

            if (config.soundCheckEnabled) {
                val le = legacyLoudness ?: LoudnessEnhancer(audioSessionId).also { legacyLoudness = it }
                le.setTargetGain(250) // +2.5 dB gentle loudness lift
                le.enabled = true
            } else {
                legacyLoudness?.let { runCatching { it.enabled = false; it.release() } }
                legacyLoudness = null
            }
        }.onFailure {
            Log.w(TAG, "Legacy audio effect apply failed: ${it.message}")
        }
    }

    @Synchronized
    fun release() {
        dynamicsProcessing?.let { dp ->
            runCatching { dp.enabled = false }
            runCatching { dp.release() }
        }
        dynamicsProcessing = null
        legacyEq?.let { eq ->
            runCatching { eq.enabled = false }
            runCatching { eq.release() }
        }
        legacyEq = null
        legacyLoudness?.let { le ->
            runCatching { le.enabled = false }
            runCatching { le.release() }
        }
        legacyLoudness = null
        currentSessionId = C.AUDIO_SESSION_ID_UNSET
    }
}
