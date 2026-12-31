package com.classical.clone.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import kotlin.math.abs

/**
 * Android 14+ (API 34) Bit-Perfect USB DAC Mixer Controller ported from Laya's MixerTransport.kt (LGPL-3.0).
 *
 * Configures AudioFlinger's `MIXER_BEHAVIOR_BIT_PERFECT` preferred mixer attributes on the attached
 * USB DAC BEFORE Media3's `DefaultAudioSink` opens its `AudioTrack`, bypassing resampling, mixing,
 * and software volume scaling whenever Bit-Perfect USB DAC mode is enabled.
 */
class BitPerfectMixerController(context: Context) {
    companion object {
        private const val TAG = "BitPerfectMixer"

        private val MEDIA_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        fun bitsForEncoding(encoding: Int): Int = when (encoding) {
            AudioFormat.ENCODING_PCM_16BIT -> 16
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
            AudioFormat.ENCODING_PCM_32BIT -> 32
            else -> 0
        }
    }

    private val audioManager: AudioManager? = context.applicationContext.getSystemService(AudioManager::class.java)

    @Volatile
    var enabled: Boolean = false
        set(value) {
            field = value
            if (!value) clear()
        }

    private var activeUsbDevice: AudioDeviceInfo? = null
    private var activeMixerAttr: AudioMixerAttributes? = null
    private var mixerListenerRegistered = false

    private val mixerListener: Any? = if (Build.VERSION.SDK_INT >= 34) {
        AudioManager.OnPreferredMixerAttributesChangedListener { attr, changedDevice, newAttr ->
            if (attr.usage == AudioAttributes.USAGE_MEDIA && changedDevice.id == activeUsbDevice?.id) {
                if (newAttr == null || newAttr.mixerBehavior != AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT) {
                    Log.w(TAG, "Bit-perfect mixer attributes overridden externally on ${changedDevice.productName}")
                    activeMixerAttr = null
                    LosslessOutputMonitor.updateBitPerfectActive(false)
                }
            }
        }
    } else {
        null
    }

    /**
     * Attempts to engage Android 14+ bit-perfect USB mixer attributes for the incoming audio format.
     * Returns the pinned USB [AudioDeviceInfo] if active, or `null` if bit-perfect is disabled/unsupported.
     */
    @Synchronized
    fun prepareForFormat(sampleRateHz: Int, sourceBits: Int, channelCount: Int): AudioDeviceInfo? {
        if (!enabled || Build.VERSION.SDK_INT < 34) {
            clear()
            return null
        }
        val manager = audioManager ?: return null
        return prepareApi34(manager, sampleRateHz, sourceBits, channelCount)
    }

    @RequiresApi(34)
    private fun prepareApi34(
        manager: AudioManager,
        sampleRateHz: Int,
        sourceBits: Int,
        channelCount: Int,
    ): AudioDeviceInfo? {
        val usb = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.isSink && (it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET)
        }
        if (usb == null) {
            clear()
            return null
        }

        val desiredChannels = if (channelCount == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
        val desiredRate = sampleRateHz.takeIf { it > 0 } ?: 48_000
        val desiredBits = sourceBits.takeIf { it > 0 } ?: 24

        val offered = runCatching { manager.getSupportedMixerAttributes(usb) }
            .getOrDefault(emptyList())
            .filter {
                it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT &&
                    it.format.channelMask == desiredChannels &&
                    bitsForEncoding(it.format.encoding) > 0
            }

        if (offered.isEmpty()) {
            Log.d(TAG, "USB DAC '${usb.productName}' does not expose MIXER_BEHAVIOR_BIT_PERFECT")
            clear()
            return null
        }

        // Prefer exact sample rate match; otherwise nearest integer multiple or closest rate >= desiredRate
        val bestRate = offered.map { it.format.sampleRate }.distinct().minByOrNull { rate ->
            when {
                rate == desiredRate -> 0
                rate > desiredRate && rate % desiredRate == 0 -> 10_000 + (rate - desiredRate)
                rate >= desiredRate -> 100_000 + (rate - desiredRate)
                else -> 1_000_000 + abs(rate - desiredRate)
            }
        } ?: return null

        val atRate = offered.filter { it.format.sampleRate == bestRate }
        val selected = atRate.minByOrNull { attr ->
            val b = bitsForEncoding(attr.format.encoding)
            when {
                b == desiredBits -> 0
                b > desiredBits -> 10 + (b - desiredBits)
                else -> 100 + (desiredBits - b)
            }
        } ?: return null

        if (activeUsbDevice?.id == usb.id && activeMixerAttr == selected) {
            return usb
        }

        val applied = runCatching {
            manager.setPreferredMixerAttributes(MEDIA_ATTRIBUTES, usb, selected)
        }.getOrDefault(false)

        if (!applied) {
            Log.w(TAG, "setPreferredMixerAttributes refused on ${usb.productName}")
            clear()
            return null
        }

        if (!mixerListenerRegistered && mixerListener != null) {
            runCatching {
                @Suppress("UNCHECKED_CAST")
                manager.addOnPreferredMixerAttributesChangedListener(
                    Runnable::run,
                    mixerListener as AudioManager.OnPreferredMixerAttributesChangedListener,
                )
                mixerListenerRegistered = true
            }
        }

        activeUsbDevice = usb
        activeMixerAttr = selected
        val outBits = bitsForEncoding(selected.format.encoding)
        val outRate = selected.format.sampleRate
        Log.i(TAG, "Bit-Perfect USB DAC engaged: ${usb.productName} @ ${outBits}-bit / ${outRate} Hz")
        LosslessOutputMonitor.updateBitPerfectActive(true, sampleRateHz = outRate, bitDepth = outBits)
        return usb
    }

    @Synchronized
    fun clear() {
        val manager = audioManager
        if (Build.VERSION.SDK_INT >= 34 && manager != null) {
            activeUsbDevice?.let { usb ->
                runCatching { manager.clearPreferredMixerAttributes(MEDIA_ATTRIBUTES, usb) }
            }
            if (mixerListenerRegistered && mixerListener != null) {
                runCatching {
                    manager.removeOnPreferredMixerAttributesChangedListener(
                        mixerListener as AudioManager.OnPreferredMixerAttributesChangedListener,
                    )
                }
                mixerListenerRegistered = false
            }
        }
        activeUsbDevice = null
        activeMixerAttr = null
        LosslessOutputMonitor.updateBitPerfectActive(false)
    }

    fun release() = clear()
}
