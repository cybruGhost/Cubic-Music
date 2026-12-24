/*
 * Copyright (C) 2026 DxV Studio ~~ Dark
 *
 * Originally created by DxV Studio ~~ Dark.
 * Credits: DxV Studio, AirBeats, and Dark.
 *
 * This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
 * Any copying, modification, or redistribution of this code must strictly comply with the
 * terms of the project LICENSE file and retain full author credit.
 */

package com.darkxvenom.itune.audio

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build

/**
 * Requests Android 14+ (API 34+) platform USB bit-perfect PCM output for connected USB DACs,
 * bypassing OS software resampling and mixer attenuation when supported by hardware.
 */
class UsbBitPerfectOutput(private val manager: AudioManager?) {
    private var device: AudioDeviceInfo? = null
    private var preferredBitDepth: Int = 16
    private var preferredSampleRate: Int = 48000
    private var preferredChannels: Int = 2
    private var format: AudioFormat? = AudioFormat.Builder()
        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
        .setSampleRate(48000)
        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
        .build()
    private var enabled = false
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private var requestedDevice: AudioDeviceInfo? = null

    @Synchronized
    fun setDevice(value: AudioDeviceInfo?) {
        if (device?.id == value?.id) return
        clear()
        device = value
        apply()
    }

    @Synchronized
    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        apply()
    }

    @Synchronized
    fun setDesiredBitDepthAndRate(bitDepth: Int, sampleRate: Int, channelCount: Int) {
        val nextDepth = if (bitDepth == 32) 32 else 16
        val nextRate = sampleRate.coerceAtLeast(8000)
        val nextCh = if (channelCount == 1) 1 else 2
        if (nextDepth == preferredBitDepth && nextRate == preferredSampleRate && nextCh == preferredChannels) return
        preferredBitDepth = nextDepth
        preferredSampleRate = nextRate
        preferredChannels = nextCh
        val mask = if (nextCh == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
        val enc = if (nextDepth == 32) AudioFormat.ENCODING_PCM_FLOAT else AudioFormat.ENCODING_PCM_16BIT
        val nextFmt = runCatching {
            AudioFormat.Builder()
                .setEncoding(enc)
                .setSampleRate(nextRate)
                .setChannelMask(mask)
                .build()
        }.getOrNull() ?: return
        clear()
        format = nextFmt
        apply()
    }

    @Synchronized
    fun setFormat(value: AudioFormat?) {
        val next = value ?: return
        if (sameFormat(format, next)) return
        clear()
        format = next
        apply()
    }
    // Originally created by DxV Studio ~~ Dark | Credits: DxV Studio, AirBeats, Dark — Licensed under GPL-3.0.

    @Synchronized
    fun isConfigured(): Boolean {
        if (Build.VERSION.SDK_INT < 34 || !enabled || requestedDevice == null) return false
        return runCatching {
            val preferred = manager?.getPreferredMixerAttributes(attributes, requestedDevice!!)
            preferred?.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT &&
                sameFormat(preferred.format, format)
        }.getOrDefault(false)
    }

    @Synchronized
    fun negotiatedFormatSummary(): String? {
        val f = format ?: return null
        if (!isConfigured()) return null
        val bits = when (f.encoding) {
            AudioFormat.ENCODING_PCM_32BIT -> "32-bit Int"
            AudioFormat.ENCODING_PCM_FLOAT -> "32-bit Float"
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> "24-bit"
            else -> "16-bit"
        }
        val khz = if (f.sampleRate % 1000 == 0) "${f.sampleRate / 1000} kHz" else "${"%.1f".format(f.sampleRate / 1000.0)} kHz"
        return "$bits • $khz"
    }

    private fun apply() {
        if (Build.VERSION.SDK_INT < 34) return
        val target = device
        val pcm = format
        if (!enabled || target == null || pcm == null) {
            clear()
            return
        }
        if (target.type != AudioDeviceInfo.TYPE_USB_DEVICE && target.type != AudioDeviceInfo.TYPE_USB_HEADSET) return
        runCatching {
            val allBitPerfect = manager?.getSupportedMixerAttributes(target)
                ?.filter { it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT }
                .orEmpty()
            if (allBitPerfect.isEmpty()) return

            val encPriority = if (preferredBitDepth == 32) {
                listOf(
                    AudioFormat.ENCODING_PCM_32BIT,
                    AudioFormat.ENCODING_PCM_FLOAT,
                    AudioFormat.ENCODING_PCM_24BIT_PACKED,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
            } else {
                listOf(
                    AudioFormat.ENCODING_PCM_16BIT,
                    AudioFormat.ENCODING_PCM_24BIT_PACKED,
                    AudioFormat.ENCODING_PCM_FLOAT,
                    AudioFormat.ENCODING_PCM_32BIT,
                )
            }

            val chosen = allBitPerfect.firstOrNull { sameFormat(it.format, pcm) }
                ?: encPriority.firstNotNullOfOrNull { enc ->
                    allBitPerfect.firstOrNull { it.format.encoding == enc && it.format.sampleRate == preferredSampleRate }
                        ?: allBitPerfect.firstOrNull { it.format.encoding == enc }
                }
                ?: allBitPerfect.first()

            if (manager?.setPreferredMixerAttributes(attributes, target, chosen) == true) {
                requestedDevice = target
                format = chosen.format
            }
        }
    }

    fun clear() {
        val previous = requestedDevice
        requestedDevice = null
        if (Build.VERSION.SDK_INT >= 34 && previous != null) {
            runCatching { manager?.clearPreferredMixerAttributes(attributes, previous) }
        }
    }

    private fun sameFormat(a: AudioFormat?, b: AudioFormat?): Boolean {
        if (a == null || b == null) return a == null && b == null
        if (a === b) return true
        return runCatching {
            a.encoding == b.encoding &&
                a.sampleRate == b.sampleRate &&
                a.channelMask == b.channelMask
        }.getOrDefault(false)
    }
}
