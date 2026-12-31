package com.classical.clone.service

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AudioOutputKind(val label: String) {
    USB_DAC("USB DAC"),
    WIRED("Wired Audio"),
    HDMI("HDMI / ARC"),
    DOCK("Audio Dock"),
    BLUETOOTH("Bluetooth"),
    SPEAKER("Phone Speaker"),
}

data class AudioOutputRouteState(
    val deviceName: String = "Phone Speaker",
    val outputKind: AudioOutputKind = AudioOutputKind.SPEAKER,
    val isLosslessCapable: Boolean = false,
    val isUsbDacAttached: Boolean = false,
    val offersBitPerfect: Boolean = false,
    val maxBitPerfectSampleRateHz: Int = 0,
    val maxBitPerfectBits: Int = 0,
    val isBitPerfectActive: Boolean = false,
    val activeSampleRateHz: Int = 0,
    val activeBitDepth: Int = 0,
) {
    val statusSummary: String
        get() = when {
            isBitPerfectActive && activeSampleRateHz > 0 -> {
                val khz = formatKhz(activeSampleRateHz)
                "$deviceName · Bit-Perfect Active (${activeBitDepth}-bit / $khz)"
            }
            isUsbDacAttached && offersBitPerfect -> {
                val cap = if (maxBitPerfectSampleRateHz > 0) {
                    " (up to ${maxBitPerfectBits}-bit / ${formatKhz(maxBitPerfectSampleRateHz)})"
                } else {
                    ""
                }
                "$deviceName · Bit-Perfect Ready$cap"
            }
            isUsbDacAttached -> "$deviceName · USB Audio Connected"
            isLosslessCapable -> "$deviceName · Lossless Capable"
            else -> "$deviceName · Standard Output"
        }

    private fun formatKhz(hz: Int): String = if (hz % 1000 == 0) {
        "${hz / 1000} kHz"
    } else {
        String.format(java.util.Locale.US, "%.1f kHz", hz / 1000.0)
    }
}

/**
 * Monitors connected Android audio sinks in real time (ported from Laya's LosslessOutput.kt, GPL-3.0)
 * and probes Android 14+ `AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT` support on USB DACs.
 */
object LosslessOutputMonitor {
    private val _state = MutableStateFlow(AudioOutputRouteState())
    val state: StateFlow<AudioOutputRouteState> = _state.asStateFlow()

    @Volatile
    private var audioManager: AudioManager? = null

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refresh()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refresh()
    }

    @Synchronized
    fun init(context: Context) {
        if (audioManager != null) return
        val manager = context.applicationContext.getSystemService(AudioManager::class.java) ?: return
        audioManager = manager
        manager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        refresh()
    }

    fun updateBitPerfectActive(active: Boolean, sampleRateHz: Int = 0, bitDepth: Int = 0) {
        _state.update {
            it.copy(
                isBitPerfectActive = active,
                activeSampleRateHz = if (active) sampleRateHz else 0,
                activeBitDepth = if (active) bitDepth else 0,
            )
        }
    }

    fun refresh() {
        val manager = audioManager ?: return
        val sinks = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.isSink }

        val usb = sinks.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val wired = sinks.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
                it.type == AudioDeviceInfo.TYPE_LINE_DIGITAL
        }
        val hdmi = sinks.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_HDMI ||
                it.type == AudioDeviceInfo.TYPE_HDMI_ARC ||
                (Build.VERSION.SDK_INT >= 31 && it.type == AudioDeviceInfo.TYPE_HDMI_EARC)
        }
        val dock = sinks.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_DOCK ||
                (Build.VERSION.SDK_INT >= 34 && it.type == AudioDeviceInfo.TYPE_DOCK_ANALOG)
        }
        val bt = sinks.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }

        val (kind, device, losslessCapable) = when {
            usb != null -> Triple(AudioOutputKind.USB_DAC, usb, true)
            wired != null -> Triple(AudioOutputKind.WIRED, wired, true)
            hdmi != null -> Triple(AudioOutputKind.HDMI, hdmi, true)
            dock != null -> Triple(AudioOutputKind.DOCK, dock, true)
            bt != null -> Triple(AudioOutputKind.BLUETOOTH, bt, false)
            else -> Triple(AudioOutputKind.SPEAKER, null, false)
        }

        val name = device?.productName?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: kind.label

        var offersBp = false
        var maxRate = 0
        var maxBits = 0
        if (usb != null && Build.VERSION.SDK_INT >= 34) {
            val bpAttrs = runCatching { manager.getSupportedMixerAttributes(usb) }
                .getOrDefault(emptyList())
                .filter { it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT }
            offersBp = bpAttrs.isNotEmpty()
            for (attr in bpAttrs) {
                val r = attr.format.sampleRate
                val b = BitPerfectMixerController.bitsForEncoding(attr.format.encoding)
                if (r > maxRate) maxRate = r
                if (b > maxBits) maxBits = b
            }
        }

        _state.update { cur ->
            cur.copy(
                deviceName = name,
                outputKind = kind,
                isLosslessCapable = losslessCapable,
                isUsbDacAttached = usb != null,
                offersBitPerfect = offersBp,
                maxBitPerfectSampleRateHz = maxRate,
                maxBitPerfectBits = maxBits,
                isBitPerfectActive = if (usb == null) false else cur.isBitPerfectActive,
                activeSampleRateHz = if (usb == null) 0 else cur.activeSampleRateHz,
                activeBitDepth = if (usb == null) 0 else cur.activeBitDepth,
            )
        }
    }
}
