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

package com.darkxvenom.itune.crossmix

enum class CrossmixMode {
    OFF,
    AUTO_CROSSFADE,
    MANUAL_CROSSFADE,
    AUTOMIX,

    /** End-of-song hand-off driven by the Afterglow/transport effect (Echo, Tape stop, Filter…). */
    TRANSPORT_END,
}

enum class CrossmixLength(val scale: Float) {
    SHORT(0.6f),
    MEDIUM(1.0f),
    LONG(1.5f),
}

enum class CrossmixTempoMatch(val maxSpeedUp: Float) {
    OFF(0f),
    CLOSE(0.04f),
    FULL(0.08f),
}

enum class TransportEffect(val label: String) {
    OFF("None"),
    ECHO("Echo"),
    REWIND("Rewind"),
    TAPE_STOP("Tape stop"),
    FAR_AWAY("Fade to far"),
    REVERB("Reverb wash"),
    FILTER("Filter sweep");

    companion object {
        fun fromLabel(raw: String?): TransportEffect =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
                ?: OFF
    }
}

data class CrossmixSettings(
    val length: CrossmixLength = CrossmixLength.MEDIUM,
    val tempoMatch: CrossmixTempoMatch = CrossmixTempoMatch.FULL,
    val style: CrossmixStyle? = null,
    val stunts: Boolean = true,
    val alwaysMix: Boolean = true,
    val stretches: Boolean = true,
) {
    companion object {
        val Default = CrossmixSettings()
    }
}
