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

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlin.math.pow

@Serializable
enum class StageSource { Vocal, Center, Left, Right, Ambience, Sub }

@Immutable
@Serializable
data class StageObject(
    val id: Int,
    val source: StageSource,
    val x: Float,
    val y: Float,
    val z: Float,
    val levelDb: Float = 0f,
    val muted: Boolean = false,
    val solo: Boolean = false,
    val width: Float = 0.6f,
)

@Immutable
@Serializable
data class StageListener(
    val x: Float = 0f,
    val y: Float = 0.4f,
    val z: Float = 0f,
    val yaw: Float = 0f,
)

@Serializable
enum class StageWalls(val absorption: Float, val damping: Float) {
    Soft(0.45f, 0.7f),
    Wood(0.22f, 0.45f),
    Concrete(0.08f, 0.15f),
}

@Serializable
enum class StageSpeakers { Off, Stereo, Keep3D }

data class StageBox(val width: Float, val depth: Float, val height: Float)

@Immutable
@Serializable
data class StageSettings(
    val enabled: Boolean = false,
    val presetId: String? = StagePresets.DefaultId,
    val objects: List<StageObject> = StagePresets.Default.objects,
    val listener: StageListener = StagePresets.Default.listener,
    val roomSize: Float = StagePresets.Default.roomSize,
    val walls: StageWalls = StagePresets.Default.walls,
    val roomAmount: Float = StagePresets.Default.roomAmount,
    val levelDb: Float = 0f,
    val onSpeakers: StageSpeakers = StageSpeakers.Stereo,
    val outputKinds: Map<String, Boolean> = emptyMap(),
) {
    val box: StageBox
        get() {
            val width = 3.5f * (22f / 3.5f).pow(roomSize)
            return StageBox(width, width * 1.3f, 2.6f + 6.4f * roomSize.pow(1.5f))
        }

    fun playsOn(speaker: Boolean): Boolean = enabled && !(speaker && onSpeakers == StageSpeakers.Off)

    fun toParams(speaker: Boolean): StageParams {
        val values = FloatArray(StageNative.ParamCount)
        val b = box
        val wet = playsOn(speaker)
        values[StageNative.Enabled] = if (wet) 1f else 0f
        values[StageNative.Mode] = if (speaker && onSpeakers == StageSpeakers.Stereo) {
            StageNative.ModeSpeakers
        } else {
            StageNative.ModeHeadphones
        }
        values[StageNative.RoomWidth] = b.width
        values[StageNative.RoomDepth] = b.depth
        values[StageNative.RoomHeight] = b.height
        values[StageNative.Absorption] = walls.absorption
        values[StageNative.Damping] = walls.damping
        values[StageNative.RoomAmount] = roomAmount
        values[StageNative.ListenerX] = listener.x * b.width / 2f
        values[StageNative.ListenerY] = listener.y * b.height
        values[StageNative.ListenerZ] = listener.z * b.depth / 2f
        values[StageNative.ListenerYaw] = listener.yaw
        values[StageNative.Master] = stageDbToGain(levelDb)

        val soloing = objects.any { it.solo && !it.muted }
        fun gainOf(o: StageObject) = if (o.muted || (soloing && !o.solo)) 0f else stageDbToGain(o.levelDb)
        fun put(slot: Int, o: StageObject, gain: Float) {
            val at = StageNative.Objects + slot * StageNative.ObjectStride
            values[at] = o.x * b.width / 2f
            values[at + 1] = o.y * b.height
            values[at + 2] = o.z * b.depth / 2f
            values[at + 3] = gain
            values[at + 4] = o.width
        }
        StageSource.entries.forEach { source ->
            val copies = objects.filter { it.source == source }.take(StageNative.Copies)
            if (copies.isNotEmpty()) {
                copies.forEachIndexed { i, o ->
                    put(source.ordinal * StageNative.Copies + i, o, gainOf(o) / copies.size)
                }
            }
        }
        return StageParams(wet, values)
    }
}

class StageParams(val enabled: Boolean, val values: FloatArray) {
    companion object {
        val Off = StageParams(false, FloatArray(StageNative.ParamCount))
    }
}

internal fun stageDbToGain(db: Float): Float = 10f.pow(db / 20f)
