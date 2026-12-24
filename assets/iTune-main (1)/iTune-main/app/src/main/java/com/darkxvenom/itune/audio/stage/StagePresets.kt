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

object StagePresets {
    const val DefaultId = "studio"

    data class Preset(
        val id: String,
        val title: String,
        val objects: List<StageObject>,
        val listener: StageListener,
        val roomSize: Float,
        val walls: StageWalls,
        val roomAmount: Float,
    )

    private data class Spot(val x: Float, val y: Float, val z: Float)

    private fun at(x: Float, y: Float, z: Float) = Spot(x, y, z)

    private fun layout(
        vocal: Spot,
        center: Spot,
        left: Spot,
        right: Spot,
        ambience: Spot,
        width: Float,
        subs: List<Spot>,
    ): List<StageObject> {
        val main = listOf(
            StageSource.Vocal to vocal,
            StageSource.Center to center,
            StageSource.Left to left,
            StageSource.Right to right,
            StageSource.Ambience to ambience,
        ).mapIndexed { id, (source, spot) ->
            StageObject(id, source, spot.x, spot.y, spot.z, width = width)
        }
        return main + subs.mapIndexed { i, spot ->
            StageObject(main.size + i, StageSource.Sub, spot.x, spot.y, spot.z)
        }
    }

    val Default = Preset(
        id = DefaultId,
        title = "Studio",
        objects = layout(
            vocal = at(0f, 0.42f, 0.45f),
            center = at(0f, 0.4f, 0.52f),
            left = at(-0.62f, 0.4f, 0.42f),
            right = at(0.62f, 0.4f, 0.42f),
            ambience = at(0f, 0.75f, -0.7f),
            width = 0.6f,
            subs = listOf(at(0f, 0.06f, 0.55f)),
        ),
        listener = StageListener(0f, 0.39f, -0.2f),
        roomSize = 0.18f,
        walls = StageWalls.Wood,
        roomAmount = 0.35f,
    )

    val All = listOf(
        Default,
        Preset(
            id = "living",
            title = "Living room",
            objects = layout(
                vocal = at(0f, 0.38f, 0.6f),
                center = at(0f, 0.3f, 0.7f),
                left = at(-0.8f, 0.36f, 0.6f),
                right = at(0.8f, 0.36f, 0.6f),
                ambience = at(0f, 0.6f, -0.85f),
                width = 0.9f,
                subs = listOf(at(-0.85f, 0.05f, 0.85f)),
            ),
            listener = StageListener(0f, 0.35f, -0.15f),
            roomSize = 0.3f,
            walls = StageWalls.Soft,
            roomAmount = 0.45f,
        ),
        Preset(
            id = "front_row",
            title = "Front row",
            objects = layout(
                vocal = at(0f, 0.3f, 0.55f),
                center = at(0f, 0.25f, 0.75f),
                left = at(-0.45f, 0.28f, 0.6f),
                right = at(0.45f, 0.28f, 0.6f),
                ambience = at(0f, 0.6f, -0.8f),
                width = 1f,
                subs = listOf(at(-0.6f, 0.04f, 0.7f), at(0.6f, 0.04f, 0.7f)),
            ),
            listener = StageListener(0f, 0.21f, -0.3f),
            roomSize = 0.6f,
            walls = StageWalls.Wood,
            roomAmount = 0.55f,
        ),
        Preset(
            id = "on_stage",
            title = "On stage",
            objects = layout(
                vocal = at(0f, 0.3f, 0.25f),
                center = at(0f, 0.25f, -0.45f),
                left = at(-0.7f, 0.28f, 0.05f),
                right = at(0.7f, 0.28f, 0.05f),
                ambience = at(0f, 0.5f, 0.9f),
                width = 1f,
                subs = listOf(at(0f, 0.04f, -0.5f)),
            ),
            listener = StageListener(0f, 0.27f, 0f),
            roomSize = 0.45f,
            walls = StageWalls.Wood,
            roomAmount = 0.4f,
        ),
        Preset(
            id = "around",
            title = "All around",
            objects = layout(
                vocal = at(0f, 0.38f, 0.5f),
                center = at(0f, 0.9f, 0.1f),
                left = at(-0.75f, 0.38f, -0.35f),
                right = at(0.75f, 0.38f, -0.35f),
                ambience = at(0f, 0.85f, -0.6f),
                width = 0.8f,
                subs = listOf(at(0f, 0.05f, 0.6f)),
            ),
            listener = StageListener(0f, 0.35f, 0f),
            roomSize = 0.3f,
            walls = StageWalls.Soft,
            roomAmount = 0.4f,
        ),
        Preset(
            id = "hall",
            title = "Hall",
            objects = layout(
                vocal = at(0f, 0.2f, 0.55f),
                center = at(0f, 0.18f, 0.7f),
                left = at(-0.4f, 0.2f, 0.6f),
                right = at(0.4f, 0.2f, 0.6f),
                ambience = at(0f, 0.6f, -0.2f),
                width = 1f,
                subs = listOf(at(0f, 0.02f, 0.6f)),
            ),
            listener = StageListener(0f, 0.15f, -0.35f),
            roomSize = 0.9f,
            walls = StageWalls.Concrete,
            roomAmount = 0.7f,
        ),
    )

    fun apply(settings: StageSettings, preset: Preset): StageSettings = settings.copy(
        presetId = preset.id,
        objects = preset.objects,
        listener = preset.listener,
        roomSize = preset.roomSize,
        walls = preset.walls,
        roomAmount = preset.roomAmount,
    )
}
