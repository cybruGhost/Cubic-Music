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

package com.darkxvenom.itune.audio.mixer

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class BusFocus(val native: Int, val label: String) {
    All(MixerNative.FocusAll, "Full mix"),
    Mid(MixerNative.FocusMid, "Center (Mid)"),
    Side(MixerNative.FocusSide, "Sides"),
    Left(MixerNative.FocusLeft, "Left"),
    Right(MixerNative.FocusRight, "Right"),
    Centre(MixerNative.FocusLane + 1, "Center channel"),
    Lfe(MixerNative.FocusLane + 2, "Subwoofer"),
    Rear(MixerNative.FocusLane + 3, "Rear"),
    Surround(MixerNative.FocusLane + 4, "Surrounds"),
    TopFront(MixerNative.FocusLane + 5, "Top front"),
    TopRear(MixerNative.FocusLane + 6, "Top rear");

    val surroundOnly: Boolean get() = native >= MixerNative.FocusLane
}

@Immutable
@Serializable
data class MixSlot(
    val uid: Long,
    val kind: String,
    val values: List<Float>,
    val bypass: Boolean = false,
    val script: String? = null,
    val scriptName: String? = null,
    val revision: Int = 0,
) {
    val isScript: Boolean get() = kind == MixerKinds.Liveprog
}

@Immutable
@Serializable
data class MixBus(
    val id: Int,
    val name: String = "",
    val color: Int = 0,
    val songIn: Boolean = false,
    val focus: BusFocus = BusFocus.All,
    val gainDb: Float = 0f,
    val pan: Float = 0f,
    val mute: Boolean = false,
    val solo: Boolean = false,
    val sends: Map<Int, Float> = mapOf(MixerNative.Master to 1f),
    val slots: List<MixSlot> = emptyList(),
) {
    val isMaster: Boolean get() = id == MixerNative.Master

    val sendMask: Int
        get() = sends.entries.filter { it.value > 0f }.fold(0) { mask, (to, _) -> mask or (1 shl to) }
}

@Immutable
@Serializable
data class MixerState(
    val enabled: Boolean = false,
    val buses: List<MixBus> = listOf(MixBus(id = 0, songIn = true)),
    val master: MixBus = MixBus(id = MixerNative.Master, sends = emptyMap()),
    val nextUid: Long = 1,
    val presetId: String? = null,
) {
    fun bus(id: Int): MixBus? = if (id == MixerNative.Master) master else buses.firstOrNull { it.id == id }

    fun slot(uid: Long): MixSlot? = (buses + master).firstNotNullOfOrNull { b -> b.slots.firstOrNull { it.uid == uid } }

    fun withBus(id: Int, transform: (MixBus) -> MixBus): MixerState =
        if (id == MixerNative.Master) copy(master = transform(master)) else copy(buses = buses.map { if (it.id == id) transform(it) else it })

    fun withSlot(uid: Long, transform: (MixSlot) -> MixSlot): MixerState {
        fun on(bus: MixBus) = bus.copy(slots = bus.slots.map { if (it.uid == uid) transform(it) else it })
        return copy(buses = buses.map(::on), master = on(master))
    }

    fun canSend(from: Int, to: Int): Boolean {
        if (from == to) return false
        if (to == MixerNative.Master) return true
        val seen = mutableSetOf<Int>()
        val stack = ArrayDeque(listOf(to))
        while (stack.isNotEmpty()) {
            val id = stack.removeLast()
            if (id == from) return false
            if (!seen.add(id)) continue
            bus(id)?.sends?.filter { it.value > 0f && it.key != MixerNative.Master }?.keys?.forEach(stack::addLast)
        }
        return true
    }
}

@Immutable
@Serializable
data class MixPreset(val id: String, val name: String, val state: MixerState)

object MixerKinds {
    const val Liveprog = "itune.liveprog"
    const val Native = "itune.native"
    const val ModulePrefix = "module:"
}
