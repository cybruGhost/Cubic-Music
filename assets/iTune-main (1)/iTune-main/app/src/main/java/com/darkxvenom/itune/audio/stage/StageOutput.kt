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

package com.darkxvenom.itune.audio.stage

import android.Manifest
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.os.Build
import androidx.core.content.ContextCompat
import com.darkxvenom.itune.audio.AudioDeviceCategory
import com.darkxvenom.itune.audio.OutputDeviceEntry

enum class StageOutputKind { PHONE, WIRED, USB, BLUETOOTH, HDMI }

data class StageOutput(
    val key: String,
    val name: String,
    val kind: StageOutputKind,
    val guessedSpeaker: Boolean,
) {
    fun isSpeaker(settings: StageSettings): Boolean = settings.outputKinds[key] ?: guessedSpeaker

    companion object {
        val PhoneSpeaker = StageOutput("phone", "Phone speaker", StageOutputKind.PHONE, guessedSpeaker = true)

        private val SpeakerClasses = setOf(
            BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER,
            BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO,
            BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO,
            BluetoothClass.Device.AUDIO_VIDEO_HIFI_AUDIO,
            BluetoothClass.Device.AUDIO_VIDEO_VIDEO_DISPLAY_AND_LOUDSPEAKER,
        )

        fun fromEntry(context: Context?, entry: OutputDeviceEntry?): StageOutput {
            if (entry == null) return PhoneSpeaker
            val dev = entry.info
            val kind = when (entry.category) {
                AudioDeviceCategory.BLUETOOTH_BUDS -> StageOutputKind.BLUETOOTH
                AudioDeviceCategory.USB_DAC -> StageOutputKind.USB
                AudioDeviceCategory.WIRED_OR_USB_HEADPHONE -> StageOutputKind.WIRED
                AudioDeviceCategory.EXTERNAL_SPEAKER -> StageOutputKind.HDMI
                AudioDeviceCategory.BUILTIN_SPEAKER -> StageOutputKind.PHONE
                AudioDeviceCategory.HEARING_AID -> StageOutputKind.WIRED
                AudioDeviceCategory.CAST_DEVICE -> StageOutputKind.HDMI
            }
            if (kind == StageOutputKind.PHONE) return PhoneSpeaker
            val display = if (kind == StageOutputKind.WIRED) "Wired headphones" else entry.name
            val speaker = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && dev != null) {
                isSpeakerDevice(context, dev, kind)
            } else {
                kind == StageOutputKind.HDMI || entry.category == AudioDeviceCategory.BUILTIN_SPEAKER
            }
            val typeCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && dev != null) dev.type else kind.ordinal
            return StageOutput("${kind.name}:$typeCode:$display", display, kind, speaker)
        }

        private fun isSpeakerDevice(context: Context?, dev: AudioDeviceInfo, kind: StageOutputKind): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return kind == StageOutputKind.PHONE
            return when {
                kind == StageOutputKind.HDMI -> true
                Build.VERSION.SDK_INT >= 31 && dev.type == AudioDeviceInfo.TYPE_BLE_SPEAKER -> true
                dev.type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
                    dev.type == AudioDeviceInfo.TYPE_LINE_DIGITAL ||
                    dev.type == AudioDeviceInfo.TYPE_AUX_LINE -> true
                kind == StageOutputKind.BLUETOOTH && context != null -> {
                    val addr = if (Build.VERSION.SDK_INT >= 28) dev.address else null
                    bluetoothSpeaker(context, addr)
                }
                else -> false
            }
        }

        private fun bluetoothSpeaker(context: Context, address: String?): Boolean {
            if (address.isNullOrBlank()) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
            return runCatching {
                val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
                @Suppress("DEPRECATION")
                adapter?.getRemoteDevice(address)?.bluetoothClass?.deviceClass in SpeakerClasses
            }.getOrDefault(false)
        }
    }
}
