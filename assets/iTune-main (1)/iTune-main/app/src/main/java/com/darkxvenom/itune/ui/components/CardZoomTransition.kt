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

package com.darkxvenom.itune.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

@Immutable
data class CardZoomOrigin(
    val rect: Rect,
    val cornerRadiusDp: Float = 14f,
    val isCircle: Boolean = false,
    val thumbnailUrl: String? = null,
)

/**
 * Tracks window bounds of Album, Artist, and Playlist cards/avatars so opening their detail
 * screens morphs smoothly out of the exact tapped card.
 */
object CardZoomRegistry {
    private val sources = HashMap<String, CardZoomOrigin>()

    @Volatile
    var pendingOrigin: CardZoomOrigin? = null
        private set

    fun recordLayout(
        key: String,
        coords: LayoutCoordinates,
        cornerRadiusDp: Float,
        isCircle: Boolean = false,
        thumbnailUrl: String? = null,
    ) {
        if (!coords.isAttached || key.isBlank()) return
        val rect = coords.boundsInWindow()
        if (rect.width > 1f && rect.height > 1f) {
            sources[key] = CardZoomOrigin(
                rect = rect,
                cornerRadiusDp = cornerRadiusDp,
                isCircle = isCircle,
                thumbnailUrl = thumbnailUrl,
            )
        }
    }

    fun captureTap(
        key: String?,
        fallbackCoords: LayoutCoordinates? = null,
        cornerRadiusDp: Float = 14f,
        isCircle: Boolean = false,
        thumbnailUrl: String? = null,
    ) {
        val recorded = key?.let { sources[it] }
        val fromCoords = fallbackCoords?.takeIf { it.isAttached }?.boundsInWindow()?.let { r ->
            if (r.width > 1f && r.height > 1f) {
                CardZoomOrigin(r, cornerRadiusDp, isCircle, thumbnailUrl)
            } else null
        }
        pendingOrigin = fromCoords ?: recorded
    }

    fun clearPending() {
        pendingOrigin = null
    }

    fun consumeOrigin(primaryKey: String? = null, fallbackKey: String? = null): CardZoomOrigin? {
        val pending = pendingOrigin
        if (pending != null) {
            pendingOrigin = null
            return pending
        }
        return null
    }
}

fun Modifier.cardZoomSource(
    key: String?,
    cornerRadiusDp: Float = 14f,
    isCircle: Boolean = false,
    thumbnailUrl: String? = null,
): Modifier {
    if (key.isNullOrBlank()) return this
    return this.onGloballyPositioned { coords ->
        CardZoomRegistry.recordLayout(
            key = key,
            coords = coords,
            cornerRadiusDp = cornerRadiusDp,
            isCircle = isCircle,
            thumbnailUrl = thumbnailUrl,
        )
    }
}

/**
 * Coordinates smooth iOS-style background zoom-out (1.0 -> 0.92 scale + 28dp rounded corners)
 * whenever any 3-dot context/options menu is open across the app.
 */
object AppBackdropRecede {
    private const val RECEDE_AMOUNT = 0.08f
    private const val MAX_STEP = 56
    private val shapes = Array(MAX_STEP + 1) { step ->
        RoundedCornerShape((step * 0.5f).dp)
    }

    private val activeSources = mutableStateMapOf<String, Float>()

    val presence: Float
        get() = activeSources.values.maxOrNull()?.coerceIn(0f, 1f) ?: 0f

    fun update(key: String, progress: Float) {
        val clamped = progress.coerceIn(0f, 1f)
        if (clamped <= 0.001f) {
            activeSources.remove(key)
        } else {
            activeSources[key] = clamped
        }
    }

    fun clear(key: String) {
        activeSources.remove(key)
    }

    fun shapeForProgress(p: Float): RoundedCornerShape {
        val idx = (p.coerceIn(0f, 1f) * MAX_STEP + 0.5f).toInt().coerceIn(0, MAX_STEP)
        return shapes[idx]
    }

    fun Modifier.backdropRecedeLayer(presenceProvider: () -> Float = { presence }): Modifier =
        this.graphicsLayer {
            val p = presenceProvider().coerceIn(0f, 1f)
            if (p > 0.001f) {
                val s = 1f - RECEDE_AMOUNT * p
                scaleX = s
                scaleY = s
                shape = shapeForProgress(p)
                clip = true
                if (p < 0.999f) {
                    compositingStrategy = CompositingStrategy.Offscreen
                }
            }
        }
}
