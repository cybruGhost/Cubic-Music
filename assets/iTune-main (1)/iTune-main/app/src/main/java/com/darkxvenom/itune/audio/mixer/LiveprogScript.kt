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

data class ScriptKnob(
    val variable: String,
    val name: String,
    val default: Float,
    val min: Float,
    val max: Float,
    val step: Float?,
    val choices: List<String>,
)

data class LiveprogScript(
    val description: String?,
    val tags: List<String>,
    val knobs: List<ScriptKnob>,
    val hasSlider: Boolean,
    val hasSample: Boolean,
) {
    val defaults: List<Float> get() = knobs.map { it.default }

    fun kind(title: String): FxKind = FxKind(
        key = MixerKinds.Liveprog,
        name = title,
        category = CategoryScripts,
        description = description.orEmpty(),
        knobs = knobs.map { k ->
            val scale = when {
                k.choices.isNotEmpty() -> KnobScale.Choice
                k.step != null && k.step >= 1f && k.step == kotlin.math.floor(k.step) -> KnobScale.Int
                else -> KnobScale.Linear
            }
            FxKnob(k.variable, k.name, "", k.min, k.max, k.default, scale, k.choices)
        },
        meters = emptyList(),
        presets = emptyList(),
        showsTail = tags.any { it.equals("reverb", true) || it.equals("delay", true) },
        stereoOnly = false,
        origin = KindOrigin.Script,
        engineType = MixerKinds.Liveprog,
        engineSource = "",
        vars = knobs.map { it.variable },
        liveKnobs = hasSlider,
    )

    companion object {
        const val CategoryScripts = "Scripts"

        private val Knob = Regex(
            """^\s*([A-Za-z_][\w.]*)\s*:\s*(?:([A-Za-z_][\w.]*)\s*=\s*)?(-?\d*\.?\d+)\s*<\s*(-?\d*\.?\d+)\s*,\s*(-?\d*\.?\d+)\s*(?:,\s*(-?\d*\.?\d+))?\s*(?:\{([^}]*)\})?\s*>\s*(.*)$""",
        )
        private val Description = Regex("""^\s*desc\s*:\s*(.+)$""")
        private val Tags = Regex("""^[\W/]*tags\s*:\s*(.+)$""")

        fun parse(text: String): LiveprogScript {
            var description: String? = null
            var tags = emptyList<String>()
            val knobs = mutableListOf<ScriptKnob>()
            var inSection = false
            var hasSlider = false
            var hasSample = false
            for (raw in text.lineSequence()) {
                val line = raw.trimEnd()
                val trimmed = line.trimStart()
                if (trimmed.startsWith("@")) {
                    inSection = true
                    val section = trimmed.substringBefore(' ').substringBefore('\t')
                    if (section == "@slider") hasSlider = true
                    if (section == "@sample") hasSample = true
                    continue
                }
                if (inSection) continue
                Description.find(line)?.let { if (description == null) description = it.groupValues[1].trim() }
                Tags.find(line)?.let { tags = it.groupValues[1].trim().split(Regex("\\s+")).filter(String::isNotBlank) }
                val m = Knob.find(line) ?: continue
                val key = m.groupValues[1]
                val variable = m.groupValues[2].ifBlank { key }
                val min = m.groupValues[4].toFloatOrNull() ?: continue
                val max = m.groupValues[5].toFloatOrNull() ?: continue
                if (max <= min) continue
                val choices = m.groupValues[7].split(',').map(String::trim).filter(String::isNotEmpty)
                val name = m.groupValues[8].trim().removePrefix("-").ifBlank { variable }
                val default = (m.groupValues[3].toFloatOrNull() ?: min).coerceIn(min, max)
                knobs += ScriptKnob(variable, name, default, min, max, m.groupValues[6].toFloatOrNull(), choices)
            }
            return LiveprogScript(description, tags, knobs.distinctBy { it.variable }, hasSlider, hasSample)
        }
    }
}
