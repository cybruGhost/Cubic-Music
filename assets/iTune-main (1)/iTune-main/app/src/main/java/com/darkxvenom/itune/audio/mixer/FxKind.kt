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

import org.json.JSONArray
import org.json.JSONObject

enum class KnobScale { Linear, Log, Int, Choice, Toggle }

data class FxKnob(
    val id: String,
    val name: String,
    val unit: String,
    val min: Float,
    val max: Float,
    val default: Float,
    val scale: KnobScale,
    val choices: List<String> = emptyList(),
) {
    fun clamp(value: Float): Float {
        val v = if (value.isFinite()) value.coerceIn(min, max) else default
        return if (scale == KnobScale.Int || scale == KnobScale.Choice || scale == KnobScale.Toggle) kotlin.math.round(v) else v
    }

    fun toFraction(value: Float): Float = when {
        scale == KnobScale.Log && min > 0f -> (kotlin.math.ln(value / min) / kotlin.math.ln(max / min)).toFloat()
        else -> (value - min) / (max - min).coerceAtLeast(1e-6f)
    }.coerceIn(0f, 1f)

    fun fromFraction(fraction: Float): Float {
        val f = fraction.coerceIn(0f, 1f)
        val raw = if (scale == KnobScale.Log && min > 0f) {
            min * kotlin.math.exp(f * kotlin.math.ln(max / min))
        } else {
            min + f * (max - min)
        }
        return clamp(raw)
    }
}

data class FxMeter(val id: String, val name: String, val unit: String, val min: Float, val max: Float)

data class KindPreset(val name: String, val values: List<Float>)

sealed interface KindOrigin {
    data object BuiltIn : KindOrigin
    data object Script : KindOrigin
    data class Module(val moduleId: String, val moduleName: String) : KindOrigin
}

data class FxKind(
    val key: String,
    val name: String,
    val category: String,
    val description: String,
    val knobs: List<FxKnob>,
    val meters: List<FxMeter>,
    val presets: List<KindPreset>,
    val showsTail: Boolean,
    val stereoOnly: Boolean,
    val origin: KindOrigin,
    val engineType: String,
    val engineSource: String,
    val vars: List<String> = emptyList(),
    val liveKnobs: Boolean = true,
) {
    val defaults: List<Float> get() = knobs.map { it.default }

    fun fit(values: List<Float>): List<Float> = knobs.mapIndexed { i, k -> values.getOrNull(i)?.let(k::clamp) ?: k.default }

    companion object {
        fun parseAll(json: String, origin: KindOrigin, engineType: String?): List<FxKind> = runCatching {
            val array = JSONArray(json)
            (0 until array.length()).map { i -> parse(array.getJSONObject(i), origin, engineType) }
        }.getOrDefault(emptyList())

        private fun parse(o: JSONObject, origin: KindOrigin, engineType: String?): FxKind {
            val key = o.getString("key")
            val params = o.optJSONArray("params") ?: JSONArray()
            val meters = o.optJSONArray("meters") ?: JSONArray()
            val presets = o.optJSONArray("presets") ?: JSONArray()
            return FxKind(
                key = if (engineType == MixerKinds.Native && origin is KindOrigin.Module) {
                    "${MixerKinds.ModulePrefix}${origin.moduleId}/${o.getString("id")}"
                } else {
                    key
                },
                name = o.optString("name"),
                category = o.optString("category"),
                description = o.optString("description"),
                knobs = (0 until params.length()).map { i ->
                    val p = params.getJSONObject(i)
                    FxKnob(
                        id = p.optString("id"),
                        name = p.optString("name"),
                        unit = p.optString("unit"),
                        min = p.optDouble("min", 0.0).toFloat(),
                        max = p.optDouble("max", 1.0).toFloat(),
                        default = p.optDouble("def", 0.0).toFloat(),
                        scale = KnobScale.entries.getOrElse(p.optInt("scale")) { KnobScale.Linear },
                        choices = p.optString("choices").split('|').filter(String::isNotEmpty),
                    )
                },
                meters = (0 until meters.length()).map { i ->
                    val m = meters.getJSONObject(i)
                    FxMeter(m.optString("id"), m.optString("name"), m.optString("unit"), m.optDouble("min").toFloat(), m.optDouble("max").toFloat())
                },
                presets = (0 until presets.length()).map { i ->
                    val p = presets.getJSONObject(i)
                    val values = p.getJSONArray("values")
                    KindPreset(p.optString("name"), (0 until values.length()).map { values.getDouble(it).toFloat() })
                },
                showsTail = o.optBoolean("showsTail"),
                stereoOnly = o.optBoolean("stereoOnly"),
                origin = origin,
                engineType = engineType ?: key,
                engineSource = if (engineType == MixerKinds.Native) key else "",
            )
        }
    }
}
