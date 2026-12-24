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

#include <jni.h>
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <cstdio>
#include <cstring>

namespace {

// Encoding constants matching android.media.AudioFormat / Media3 C.PcmEncoding
constexpr int32_t ENC_PCM_16BIT = 2;
constexpr int32_t ENC_PCM_FLOAT = 4;
constexpr int32_t ENC_PCM_24BIT = 21;
constexpr int32_t ENC_PCM_32BIT = 22;
constexpr int32_t ENC_PCM_24BIT_PACKED = 21; // Media3 C.ENCODING_PCM_24BIT = 0x20000000 handled in Kotlin normalization
constexpr int32_t ENC_PCM_32BIT_ALT = 0x30000000;

// Fast thread-local xorshift32 PRNG for TPDF dither
struct TpdfDitherState {
    uint32_t rng = 0x9E3779B9u;

    inline float nextTpdf() {
        auto nextU = [&]() -> float {
            uint32_t x = rng;
            x ^= x << 13;
            x ^= x >> 17;
            x ^= x << 5;
            rng = x;
            // Uniform in [-0.5, 0.5]
            return (static_cast<float>(x) / 4294967295.0f) - 0.5f;
        };
        // Triangular PDF in [-1.0, 1.0]
        return nextU() + nextU();
    }
};

thread_local TpdfDitherState gDither;

inline int16_t clampInt16(float sample) {
    if (sample >= 32767.0f) return 32767;
    if (sample <= -32768.0f) return -32768;
    return static_cast<int16_t>(std::lrintf(sample));
}

inline float clampFloat(float v) {
    if (v > 1.0f) return 1.0f;
    if (v < -1.0f) return -1.0f;
    return v;
}

} // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_darkxvenom_itune_audio_NativeBitPerfectBridge_nativeGetEngineInfo(
        JNIEnv *env,
        jobject /* thiz */) {
#if defined(__aarch64__)
    const char *arch = "ARM64-NEON";
#elif defined(__arm__)
    const char *arch = "ARMv7";
#elif defined(__x86_64__)
    const char *arch = "x86_64";
#else
    const char *arch = "Native";
#endif
    char buf[128];
    std::snprintf(buf, sizeof(buf), "iTune C++ Bit-Perfect DSP (%s)", arch);
    return env->NewStringUTF(buf);
}

/**
 * Processes input PCM into 16-bit signed integer PCM.
 * - If sourceEncoding == ENC_PCM_16BIT: bit-exact memcpy (zero sample modification).
 * - If sourceEncoding == ENC_PCM_FLOAT / 24-bit / 32-bit: TPDF dithered 16-bit quantization.
 * Returns number of output bytes written.
 */
JNIEXPORT jint JNICALL
Java_com_darkxvenom_itune_audio_NativeBitPerfectBridge_nativeProcessToPcm16(
        JNIEnv *env,
        jobject /* thiz */,
        jobject inBuffer,
        jint inOffset,
        jint inBytes,
        jobject outBuffer,
        jint sourceEncoding,
        jboolean applyDither) {
    auto *inRaw = static_cast<const uint8_t *>(env->GetDirectBufferAddress(inBuffer));
    auto *outRaw = static_cast<uint8_t *>(env->GetDirectBufferAddress(outBuffer));
    if (!inRaw || !outRaw || inBytes <= 0) return 0;

    const uint8_t *src = inRaw + inOffset;

    if (sourceEncoding == ENC_PCM_16BIT) {
        std::memcpy(outRaw, src, static_cast<size_t>(inBytes));
        return inBytes;
    }

    auto *dst16 = reinterpret_cast<int16_t *>(outRaw);

    if (sourceEncoding == ENC_PCM_FLOAT) {
        const int32_t sampleCount = inBytes / 4;
        const auto *srcF = reinterpret_cast<const float *>(src);
        for (int32_t i = 0; i < sampleCount; ++i) {
            float scaled = clampFloat(srcF[i]) * 32767.0f;
            if (applyDither) {
                scaled += gDither.nextTpdf();
            }
            dst16[i] = clampInt16(scaled);
        }
        return sampleCount * 2;
    }

    if (sourceEncoding == ENC_PCM_32BIT || sourceEncoding == ENC_PCM_32BIT_ALT) {
        const int32_t sampleCount = inBytes / 4;
        const auto *src32 = reinterpret_cast<const int32_t *>(src);
        for (int32_t i = 0; i < sampleCount; ++i) {
            float scaled = static_cast<float>(src32[i]) / 65536.0f;
            if (applyDither) {
                scaled += gDither.nextTpdf();
            }
            dst16[i] = clampInt16(scaled);
        }
        return sampleCount * 2;
    }

    if (sourceEncoding == ENC_PCM_24BIT || sourceEncoding == ENC_PCM_24BIT_PACKED) {
        const int32_t sampleCount = inBytes / 3;
        for (int32_t i = 0; i < sampleCount; ++i) {
            int32_t s24 = (static_cast<int32_t>(src[i * 3])) |
                          (static_cast<int32_t>(src[i * 3 + 1]) << 8) |
                          (static_cast<int32_t>(static_cast<int8_t>(src[i * 3 + 2])) << 16);
            float scaled = static_cast<float>(s24) / 256.0f;
            if (applyDither) {
                scaled += gDither.nextTpdf();
            }
            dst16[i] = clampInt16(scaled);
        }
        return sampleCount * 2;
    }

    std::memcpy(outRaw, src, static_cast<size_t>(inBytes));
    return inBytes;
}

/**
 * Processes input PCM into 32-bit float PCM (or bit-exact 32-bit pass-through).
 * - If sourceEncoding == ENC_PCM_FLOAT: bit-exact memcpy (zero sample modification).
 * - If sourceEncoding == ENC_PCM_16BIT / 24-bit / 32-bit int: lossless promotion to 32-bit float.
 * Returns number of output bytes written.
 */
JNIEXPORT jint JNICALL
Java_com_darkxvenom_itune_audio_NativeBitPerfectBridge_nativeProcessToPcm32Float(
        JNIEnv *env,
        jobject /* thiz */,
        jobject inBuffer,
        jint inOffset,
        jint inBytes,
        jobject outBuffer,
        jint sourceEncoding) {
    auto *inRaw = static_cast<const uint8_t *>(env->GetDirectBufferAddress(inBuffer));
    auto *outRaw = static_cast<uint8_t *>(env->GetDirectBufferAddress(outBuffer));
    if (!inRaw || !outRaw || inBytes <= 0) return 0;

    const uint8_t *src = inRaw + inOffset;

    if (sourceEncoding == ENC_PCM_FLOAT) {
        std::memcpy(outRaw, src, static_cast<size_t>(inBytes));
        return inBytes;
    }

    auto *dstF = reinterpret_cast<float *>(outRaw);

    if (sourceEncoding == ENC_PCM_16BIT) {
        const int32_t sampleCount = inBytes / 2;
        const auto *src16 = reinterpret_cast<const int16_t *>(src);
        constexpr float kInv16 = 1.0f / 32768.0f;
        for (int32_t i = 0; i < sampleCount; ++i) {
            dstF[i] = static_cast<float>(src16[i]) * kInv16;
        }
        return sampleCount * 4;
    }

    if (sourceEncoding == ENC_PCM_32BIT || sourceEncoding == ENC_PCM_32BIT_ALT) {
        const int32_t sampleCount = inBytes / 4;
        const auto *src32 = reinterpret_cast<const int32_t *>(src);
        constexpr float kInv32 = 1.0f / 2147483648.0f;
        for (int32_t i = 0; i < sampleCount; ++i) {
            dstF[i] = static_cast<float>(src32[i]) * kInv32;
        }
        return sampleCount * 4;
    }

    if (sourceEncoding == ENC_PCM_24BIT || sourceEncoding == ENC_PCM_24BIT_PACKED) {
        const int32_t sampleCount = inBytes / 3;
        constexpr float kInv24 = 1.0f / 8388608.0f;
        for (int32_t i = 0; i < sampleCount; ++i) {
            int32_t s24 = (static_cast<int32_t>(src[i * 3])) |
                          (static_cast<int32_t>(src[i * 3 + 1]) << 8) |
                          (static_cast<int32_t>(static_cast<int8_t>(src[i * 3 + 2])) << 16);
            dstF[i] = static_cast<float>(s24) * kInv24;
        }
        return sampleCount * 4;
    }

    std::memcpy(outRaw, src, static_cast<size_t>(inBytes));
    return inBytes;
}

/**
 * Measures peak amplitude in [0.0f, 1.0f] on the output PCM buffer for live C++ telemetry.
 */
JNIEXPORT jfloat JNICALL
Java_com_darkxvenom_itune_audio_NativeBitPerfectBridge_nativeMeasurePeak(
        JNIEnv *env,
        jobject /* thiz */,
        jobject outBuffer,
        jint outBytes,
        jint encoding) {
    auto *raw = static_cast<const uint8_t *>(env->GetDirectBufferAddress(outBuffer));
    if (!raw || outBytes <= 0) return 0.0f;

    float peak = 0.0f;
    if (encoding == ENC_PCM_FLOAT) {
        const int32_t n = outBytes / 4;
        const auto *f = reinterpret_cast<const float *>(raw);
        for (int32_t i = 0; i < n; i += 4) {
            float v = std::fabs(f[i]);
            if (v > peak) peak = v;
        }
    } else if (encoding == ENC_PCM_16BIT) {
        const int32_t n = outBytes / 2;
        const auto *s = reinterpret_cast<const int16_t *>(raw);
        for (int32_t i = 0; i < n; i += 4) {
            float v = std::fabs(static_cast<float>(s[i])) / 32768.0f;
            if (v > peak) peak = v;
        }
    }
    return std::min(1.0f, peak);
}

} // extern "C"
