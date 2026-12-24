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
#include <cstring>
#include <vector>

namespace itune_transition {

namespace {

constexpr float kPi = 3.14159265358979323846f;
constexpr float kTwoPi = 6.28318530717958647692f;
constexpr float kOpenHz = 20000.0f;
constexpr int kHistorySeconds = 8;
constexpr float kMaxEchoSeconds = 4.0f;
constexpr int kMaxDelayMs = 450;
constexpr int kSubBlock = 32;

inline float clampf(float v, float lo, float hi) {
    return v < lo ? lo : (v > hi ? hi : v);
}

inline double clampd(double v, double lo, double hi) {
    return v < lo ? lo : (v > hi ? hi : v);
}

struct Svf {
    float ic1eq = 0.0f;
    float ic2eq = 0.0f;

    void clear() { ic1eq = 0.0f; ic2eq = 0.0f; }

    inline void step(float v0, float g, float k, float& lp, float& bp, float& hp) {
        float a1 = 1.0f / (1.0f + g * (g + k));
        float a2 = g * a1;
        float a3 = g * a2;
        float v3 = v0 - ic2eq;
        float v1 = a1 * ic1eq + a2 * v3;
        float v2 = ic2eq + a2 * ic1eq + a3 * v3;
        ic1eq = 2.0f * v1 - ic1eq;
        ic2eq = 2.0f * v2 - ic2eq;
        lp = v2;
        bp = v1;
        hp = v0 - k * v1 - v2;
    }

    inline float lowpass(float x, float hz, float q, float fs) {
        float g = std::tan(kPi * clampf(hz, 20.0f, fs * 0.45f) / fs);
        float k = 1.0f / std::max(0.2f, q);
        float lp, bp, hp;
        step(x, g, k, lp, bp, hp);
        return lp;
    }

    inline float highpass(float x, float hz, float q, float fs) {
        float g = std::tan(kPi * clampf(hz, 20.0f, fs * 0.45f) / fs);
        float k = 1.0f / std::max(0.2f, q);
        float lp, bp, hp;
        step(x, g, k, lp, bp, hp);
        return hp;
    }

    inline float bandpass(float x, float hz, float q, float fs) {
        float g = std::tan(kPi * clampf(hz, 20.0f, fs * 0.45f) / fs);
        float k = 1.0f / std::max(0.2f, q);
        float lp, bp, hp;
        step(x, g, k, lp, bp, hp);
        return bp;
    }
};

struct ReverbWash {
    static constexpr int kNumCombs = 8;
    static constexpr int kNumAllpass = 4;
    static constexpr int kStereoSpread = 23;

    int rate = 0;
    std::vector<float> combL[kNumCombs], combR[kNumCombs];
    int combIdxL[kNumCombs]{}, combIdxR[kNumCombs]{};
    float combStoreL[kNumCombs]{}, combStoreR[kNumCombs]{};

    std::vector<float> apL[kNumAllpass], apR[kNumAllpass];
    int apIdxL[kNumAllpass]{}, apIdxR[kNumAllpass]{};

    void setup(int sampleRate) {
        if (rate == sampleRate && !combL[0].empty()) return;
        rate = sampleRate;
        static constexpr int combTunings[kNumCombs] = {1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617};
        static constexpr int apTunings[kNumAllpass] = {556, 441, 341, 225};
        double scale = static_cast<double>(sampleRate) / 44100.0;
        for (int i = 0; i < kNumCombs; ++i) {
            int lenL = std::max(32, static_cast<int>(combTunings[i] * scale));
            int lenR = std::max(32, static_cast<int>((combTunings[i] + kStereoSpread) * scale));
            combL[i].assign(lenL, 0.0f);
            combR[i].assign(lenR, 0.0f);
            combIdxL[i] = 0; combIdxR[i] = 0;
            combStoreL[i] = 0.0f; combStoreR[i] = 0.0f;
        }
        for (int i = 0; i < kNumAllpass; ++i) {
            int lenL = std::max(16, static_cast<int>(apTunings[i] * scale));
            int lenR = std::max(16, static_cast<int>((apTunings[i] + kStereoSpread) * scale));
            apL[i].assign(lenL, 0.0f);
            apR[i].assign(lenR, 0.0f);
            apIdxL[i] = 0; apIdxR[i] = 0;
        }
    }

    void clear() {
        for (int i = 0; i < kNumCombs; ++i) {
            std::fill(combL[i].begin(), combL[i].end(), 0.0f);
            std::fill(combR[i].begin(), combR[i].end(), 0.0f);
            combIdxL[i] = 0; combIdxR[i] = 0;
            combStoreL[i] = 0.0f; combStoreR[i] = 0.0f;
        }
        for (int i = 0; i < kNumAllpass; ++i) {
            std::fill(apL[i].begin(), apL[i].end(), 0.0f);
            std::fill(apR[i].begin(), apR[i].end(), 0.0f);
            apIdxL[i] = 0; apIdxR[i] = 0;
        }
    }

    void release() {
        rate = 0;
        for (int i = 0; i < kNumCombs; ++i) {
            std::vector<float>().swap(combL[i]);
            std::vector<float>().swap(combR[i]);
        }
        for (int i = 0; i < kNumAllpass; ++i) {
            std::vector<float>().swap(apL[i]);
            std::vector<float>().swap(apR[i]);
        }
    }

    inline void process(float inL, float inR, float sizeParam, float freeze, float& outL, float& outR) {
        if (combL[0].empty()) { outL = 0.0f; outR = 0.0f; return; }
        float room = clampf(0.70f + 0.28f * sizeParam, 0.70f, 0.985f);
        if (freeze > 0.01f) room = room + (0.998f - room) * clampf(freeze, 0.0f, 1.0f);
        float damp = 0.35f * (1.0f - clampf(freeze, 0.0f, 1.0f));
        float input = (inL + inR) * 0.018f * (1.0f - clampf(freeze, 0.0f, 1.0f));

        float accL = 0.0f, accR = 0.0f;
        for (int i = 0; i < kNumCombs; ++i) {
            auto& bL = combL[i];
            int idxL = combIdxL[i];
            float yL = bL[idxL];
            combStoreL[i] = yL * (1.0f - damp) + combStoreL[i] * damp;
            bL[idxL] = input + combStoreL[i] * room;
            combIdxL[i] = (idxL + 1 < static_cast<int>(bL.size())) ? idxL + 1 : 0;
            accL += yL;

            auto& bR = combR[i];
            int idxR = combIdxR[i];
            float yR = bR[idxR];
            combStoreR[i] = yR * (1.0f - damp) + combStoreR[i] * damp;
            bR[idxR] = input + combStoreR[i] * room;
            combIdxR[i] = (idxR + 1 < static_cast<int>(bR.size())) ? idxR + 1 : 0;
            accR += yR;
        }
        for (int i = 0; i < kNumAllpass; ++i) {
            auto& aL = apL[i];
            int idxL = apIdxL[i];
            float bufL = aL[idxL];
            float yL = -accL + bufL;
            aL[idxL] = accL + bufL * 0.5f;
            apIdxL[i] = (idxL + 1 < static_cast<int>(aL.size())) ? idxL + 1 : 0;
            accL = yL;

            auto& aR = apR[i];
            int idxR = apIdxR[i];
            float bufR = aR[idxR];
            float yR = -accR + bufR;
            aR[idxR] = accR + bufR * 0.5f;
            apIdxR[i] = (idxR + 1 < static_cast<int>(aR.size())) ? idxR + 1 : 0;
            accR = yR;
        }
        outL = accL * 0.65f;
        outR = accR * 0.65f;
    }
};

// Flat float parameter indices passed from CrossmixTransitionAudioProcessor (length = 28)
enum ParamIdx {
    P_GAIN = 0,
    P_LOW_CUT_HZ = 1,
    P_HIGH_CUT_HZ = 2,
    P_RESONANCE = 3,
    P_LOW_BAND = 4,
    P_MID_BAND = 5,
    P_HIGH_BAND = 6,
    P_VOCAL_CENTER_CUT = 7,
    P_SIDE_CUT = 8,
    P_BASS_CUT = 9,
    P_ECHO_SEND = 10,
    P_ECHO_BEATS = 11,
    P_ECHO_FEEDBACK = 12,
    P_ECHO_TONE = 13,
    P_ECHO_PINGPONG = 14,
    P_REVERB_SEND = 15,
    P_REVERB_SIZE = 16,
    P_REVERB_FREEZE = 17,
    P_GATE_DEPTH = 18,
    P_GATE_DIVISION = 19,
    P_GATE_DUTY = 20,
    P_FLANGER_MIX = 21,
    P_FLANGER_RATE = 22,
    P_CRUSH = 23,
    P_PAN = 24,
    P_WIDTH = 25,
    P_NOISE_LEVEL = 26,
    P_NOISE_HZ = 27,
    P_DECK_MODE = 28,      // 0=Live, 1=Loop, 2=SpinBack, 3=TapeStop
    P_DECK_AMOUNT = 29,
    P_DECK_MARK_CHANGE = 30, // 1 if loop mark restarted this block
    P_BEAT_LOCK_DELAY_MS = 31,
    P_MUSICAL_BEAT_MS = 32,
    P_BEAT_POS = 33,       // continuous transition beat at start of call
    P_BEATS_PER_FRAME = 34,
    P_HEADROOM = 35,
    P_COUNT = 36
};

struct DspContext {
    int rate = 0;
    std::vector<float> historyL;
    std::vector<float> historyR;
    int historyMask = 0;
    int64_t writeHead = 0;

    std::vector<float> delayRingL;
    std::vector<float> delayRingR;
    int delayMask = 0;
    int64_t delayWrite = 0;
    double currentDelayFrames = 0.0;

    std::vector<float> echoL;
    std::vector<float> echoR;
    int echoCursor = 0;
    float echoToneL = 0.0f;
    float echoToneR = 0.0f;
    float echoLowL = 0.0f;
    float echoLowR = 0.0f;

    ReverbWash reverb;
    Svf hpL, hpR, lpL, lpR;
    Svf bandLowL, bandLowR, bandHighL, bandHighR;
    Svf bassCutL1, bassCutL2, bassCutR1, bassCutR2;
    Svf noiseFilter;
    float bassCutMix = 0.0f;

    std::vector<float> flangerL;
    std::vector<float> flangerR;
    int flangerCursor = 0;
    double flangerPhase = 0.0;

    float crushHoldL = 0.0f;
    float crushHoldR = 0.0f;
    float crushCounter = 0.0f;
    uint32_t noiseSeed = 0x2545F491u;
    float gateLevel = 1.0f;

    int deckMode = 0;
    double readHead = 0.0;
    double deckSpeed = 1.0;
    double loopStart = 0.0;
    double loopFrames = 0.0;
    float deckFade = 1.0f;

    // Smoothed parameters
    float gain = 1.0f;
    float lowBand = 1.0f, midBand = 1.0f, highBand = 1.0f;
    float vocalCenterCut = 0.0f, sideCut = 0.0f;
    float echoSend = 0.0f, reverbSend = 0.0f;
    float flangerMix = 0.0f, crush = 0.0f;
    float panAngle = 0.0f, width = 1.0f;
    float noiseLevel = 0.0f;
    float peak = 0.0f;
    bool initialized = false;

    void ensure(int sampleRate) {
        if (rate == sampleRate && !historyL.empty()) return;
        rate = sampleRate;

        int hSize = 1;
        int minHistory = std::max(4096, sampleRate * kHistorySeconds);
        while (hSize < minHistory) hSize <<= 1;
        historyL.assign(hSize, 0.0f);
        historyR.assign(hSize, 0.0f);
        historyMask = hSize - 1;

        int dSize = 1;
        int minDelay = std::max(2048, (sampleRate * kMaxDelayMs) / 1000 + 256);
        while (dSize < minDelay) dSize <<= 1;
        delayRingL.assign(dSize, 0.0f);
        delayRingR.assign(dSize, 0.0f);
        delayMask = dSize - 1;

        int echoFrames = std::max(1024, static_cast<int>(sampleRate * kMaxEchoSeconds));
        echoL.assign(echoFrames, 0.0f);
        echoR.assign(echoFrames, 0.0f);

        int flgFrames = std::max(64, static_cast<int>(sampleRate * 0.025f) + 8);
        flangerL.assign(flgFrames, 0.0f);
        flangerR.assign(flgFrames, 0.0f);

        reverb.setup(sampleRate);
        clearState(false);
    }

    void clearState(bool keepDelayAndHistory) {
        if (!keepDelayAndHistory) {
            std::fill(historyL.begin(), historyL.end(), 0.0f);
            std::fill(historyR.begin(), historyR.end(), 0.0f);
            writeHead = 0;
            std::fill(delayRingL.begin(), delayRingL.end(), 0.0f);
            std::fill(delayRingR.begin(), delayRingR.end(), 0.0f);
            delayWrite = 0;
            currentDelayFrames = 0.0;
            peak = 0.0f;
        }
        std::fill(echoL.begin(), echoL.end(), 0.0f);
        std::fill(echoR.begin(), echoR.end(), 0.0f);
        echoCursor = 0;
        echoToneL = echoToneR = echoLowL = echoLowR = 0.0f;
        reverb.clear();
        hpL.clear(); hpR.clear(); lpL.clear(); lpR.clear();
        bandLowL.clear(); bandLowR.clear(); bandHighL.clear(); bandHighR.clear();
        bassCutL1.clear(); bassCutL2.clear(); bassCutR1.clear(); bassCutR2.clear();
        noiseFilter.clear();
        bassCutMix = 0.0f;
        std::fill(flangerL.begin(), flangerL.end(), 0.0f);
        std::fill(flangerR.begin(), flangerR.end(), 0.0f);
        flangerCursor = 0;
        flangerPhase = 0.0;
        crushHoldL = crushHoldR = crushCounter = 0.0f;
        gateLevel = 1.0f;
        deckMode = 0;
        readHead = static_cast<double>(writeHead);
        deckSpeed = 1.0;
        deckFade = 1.0f;
        initialized = false;
    }

    inline float readHistory(const std::vector<float>& ring, double pos) const {
        if (pos < 0.0) pos = 0.0;
        int64_t idx0 = static_cast<int64_t>(std::floor(pos));
        float frac = static_cast<float>(pos - static_cast<double>(idx0));
        float s0 = ring[static_cast<size_t>(idx0) & historyMask];
        float s1 = ring[static_cast<size_t>(idx0 + 1) & historyMask];
        return s0 + (s1 - s0) * frac;
    }

    inline float nextNoise() {
        noiseSeed ^= noiseSeed << 13;
        noiseSeed ^= noiseSeed >> 17;
        noiseSeed ^= noiseSeed << 5;
        return (static_cast<int32_t>(noiseSeed) * (1.0f / 2147483648.0f));
    }

    void processFrames(const float* inL, const float* inR, float* outL, float* outR, int frames, const float* p) {
        if (rate <= 0 || historyL.empty()) return;
        float fs = static_cast<float>(rate);
        if (!initialized) {
            gain = p[P_GAIN];
            lowBand = p[P_LOW_BAND];
            midBand = p[P_MID_BAND];
            highBand = p[P_HIGH_BAND];
            vocalCenterCut = p[P_VOCAL_CENTER_CUT];
            sideCut = p[P_SIDE_CUT];
            echoSend = p[P_ECHO_SEND];
            reverbSend = p[P_REVERB_SEND];
            flangerMix = p[P_FLANGER_MIX];
            crush = p[P_CRUSH];
            panAngle = clampf(p[P_PAN], -1.0f, 1.0f) * (kPi * 0.25f);
            width = p[P_WIDTH];
            noiseLevel = p[P_NOISE_LEVEL];
            initialized = true;
        }

        float tgtGain = p[P_GAIN];
        float tgtLowCut = p[P_LOW_CUT_HZ];
        float tgtHighCut = p[P_HIGH_CUT_HZ];
        float q = clampf(p[P_RESONANCE], 0.5f, 3.0f);
        float tgtLow = p[P_LOW_BAND];
        float tgtMid = p[P_MID_BAND];
        float tgtHigh = p[P_HIGH_BAND];
        float tgtVocalCut = p[P_VOCAL_CENTER_CUT];
        float tgtSideCut = p[P_SIDE_CUT];
        float tgtBassCut = p[P_BASS_CUT];
        float tgtEchoSend = p[P_ECHO_SEND];
        float echoFb = clampf(p[P_ECHO_FEEDBACK], 0.0f, 0.88f);
        float echoTone = clampf(p[P_ECHO_TONE], 0.0f, 1.0f);
        bool echoPingPong = p[P_ECHO_PINGPONG] > 0.5f;
        float musicalBeatMs = std::max(180.0f, p[P_MUSICAL_BEAT_MS]);
        int echoDelaySamples = clampf(
            (p[P_ECHO_BEATS] * musicalBeatMs * 0.001f) * fs,
            32.0f,
            static_cast<float>(echoL.size() - 2)
        );

        float tgtReverbSend = p[P_REVERB_SEND];
        float revSize = p[P_REVERB_SIZE];
        float revFreeze = p[P_REVERB_FREEZE];

        float gateDepth = clampf(p[P_GATE_DEPTH], 0.0f, 1.0f);
        float gateDiv = std::max(0.5f, p[P_GATE_DIVISION]);
        float gateDuty = clampf(p[P_GATE_DUTY], 0.1f, 0.9f);

        float tgtFlgMix = p[P_FLANGER_MIX];
        float flgRate = clampf(p[P_FLANGER_RATE], 0.05f, 4.0f);
        float tgtCrush = p[P_CRUSH];
        float tgtPanAngle = clampf(p[P_PAN], -1.0f, 1.0f) * (kPi * 0.25f);
        float tgtWidth = p[P_WIDTH];
        float tgtNoiseLevel = p[P_NOISE_LEVEL];
        float noiseHz = p[P_NOISE_HZ];

        int wantDeck = static_cast<int>(p[P_DECK_MODE]);
        float deckAmt = p[P_DECK_AMOUNT];
        if (wantDeck != deckMode || (wantDeck == 1 && p[P_DECK_MARK_CHANGE] > 0.5f)) {
            if (wantDeck == 0) {
                deckFade = 0.0f;
                deckMode = 0;
            } else if (wantDeck == 1) {
                if (deckMode != 1) loopStart = static_cast<double>(writeHead);
                loopFrames = std::max(128.0, (static_cast<double>(deckAmt) * musicalBeatMs * 0.001) * rate);
                readHead = loopStart;
                deckSpeed = 1.0;
                deckMode = 1;
            } else {
                if (deckMode == 0) readHead = static_cast<double>(writeHead);
                deckMode = wantDeck;
            }
        }
        if (deckMode == 2) { // SpinBack
            deckSpeed = 1.0 - 4.5 * clampf(deckAmt, 0.0f, 1.0f);
        } else if (deckMode == 3) { // TapeStop
            float remain = 1.0f - clampf(deckAmt, 0.0f, 1.0f);
            deckSpeed = std::max(0.0, static_cast<double>(remain * remain));
        }

        double targetDelayFrames = clampd(static_cast<double>(p[P_BEAT_LOCK_DELAY_MS]) * 0.001 * rate, 0.0, static_cast<double>(delayRingL.size() - 64));
        double delayGlidePerFrame = (rate > 0) ? (0.002 * rate / std::max(1, rate)) : 0.002;
        if (std::abs(targetDelayFrames - currentDelayFrames) > 4.0) {
            delayGlidePerFrame = clampd(std::abs(targetDelayFrames - currentDelayFrames) / (0.18 * rate), 0.001, 0.02);
        } else {
            delayGlidePerFrame = 0.002;
        }

        double beatPos = static_cast<double>(p[P_BEAT_POS]);
        double beatsPerFrame = static_cast<double>(p[P_BEATS_PER_FRAME]);
        float headroom = clampf(p[P_HEADROOM], 0.35f, 1.0f);

        float smoothAlpha = 1.0f - std::exp(-1.0f / std::max(1.0f, fs * 0.012f));
        float bassMixStep = 1.0f / std::max(1.0f, fs * 0.03f);
        float flgPhaseStep = kTwoPi * flgRate / fs;
        float toneCoeff = 0.15f + 0.72f * echoTone;

        for (int i = 0; i < frames; ++i) {
            gain += (tgtGain - gain) * smoothAlpha;
            lowBand += (tgtLow - lowBand) * smoothAlpha;
            midBand += (tgtMid - midBand) * smoothAlpha;
            highBand += (tgtHigh - highBand) * smoothAlpha;
            vocalCenterCut += (tgtVocalCut - vocalCenterCut) * smoothAlpha;
            sideCut += (tgtSideCut - sideCut) * smoothAlpha;
            echoSend += (tgtEchoSend - echoSend) * smoothAlpha;
            reverbSend += (tgtReverbSend - reverbSend) * smoothAlpha;
            flangerMix += (tgtFlgMix - flangerMix) * smoothAlpha;
            crush += (tgtCrush - crush) * smoothAlpha;
            panAngle += (tgtPanAngle - panAngle) * smoothAlpha;
            width += (tgtWidth - width) * smoothAlpha;
            noiseLevel += (tgtNoiseLevel - noiseLevel) * smoothAlpha;

            if (tgtBassCut > bassCutMix) bassCutMix = std::min(1.0f, bassCutMix + bassMixStep);
            else bassCutMix = std::max(0.0f, bassCutMix - bassMixStep);

            // Push dry sample into deck history
            size_t hw = static_cast<size_t>(writeHead) & historyMask;
            historyL[hw] = inL[i];
            historyR[hw] = inR[i];

            float srcL = inL[i];
            float srcR = inR[i];
            if (deckMode == 1) { // Loop roll
                double minSafe = static_cast<double>(writeHead - historyMask + 64);
                if (readHead < minSafe) readHead = minSafe;
                srcL = readHistory(historyL, readHead);
                srcR = readHistory(historyR, readHead);
                readHead += 1.0;
                if (readHead >= loopStart + loopFrames) readHead = loopStart;
            } else if (deckMode == 2 || deckMode == 3) {
                double maxRead = static_cast<double>(writeHead);
                double minSafe = static_cast<double>(writeHead - historyMask + 64);
                readHead = clampd(readHead + deckSpeed, minSafe, maxRead);
                srcL = readHistory(historyL, readHead);
                srcR = readHistory(historyR, readHead);
            } else if (deckFade < 1.0f) {
                deckFade = std::min(1.0f, deckFade + 0.0025f);
            }
            writeHead++;

            // Beat-lock micro ring delay (after deck read so beat phase locks cleanly)
            size_t dw = static_cast<size_t>(delayWrite) & delayMask;
            delayRingL[dw] = srcL;
            delayRingR[dw] = srcR;
            if (currentDelayFrames < targetDelayFrames) {
                currentDelayFrames = std::min(targetDelayFrames, currentDelayFrames + delayGlidePerFrame);
            } else if (currentDelayFrames > targetDelayFrames) {
                currentDelayFrames = std::max(targetDelayFrames, currentDelayFrames - delayGlidePerFrame);
            }
            if (currentDelayFrames > 0.25) {
                double rPos = static_cast<double>(delayWrite) - currentDelayFrames;
                if (rPos < 0.0) rPos = 0.0;
                int64_t d0 = static_cast<int64_t>(std::floor(rPos));
                float dFrac = static_cast<float>(rPos - static_cast<double>(d0));
                size_t p0 = static_cast<size_t>(d0) & delayMask;
                size_t p1 = static_cast<size_t>(d0 + 1) & delayMask;
                srcL = delayRingL[p0] + (delayRingL[p1] - delayRingL[p0]) * dFrac;
                srcR = delayRingR[p0] + (delayRingR[p1] - delayRingR[p0]) * dFrac;
            }
            delayWrite++;

            // 1) High-pass / Low-pass sweep
            float sL = srcL, sR = srcR;
            if (tgtLowCut > 22.0f) {
                sL = hpL.highpass(sL, tgtLowCut, q, fs);
                sR = hpR.highpass(sR, tgtLowCut, q, fs);
            }
            if (tgtHighCut < kOpenHz - 40.0f) {
                sL = lpL.lowpass(sL, tgtHighCut, q, fs);
                sR = lpR.lowpass(sR, tgtHighCut, q, fs);
            }

            // 2) 24 dB/oct Steep Bass Cut @ 200 Hz
            if (bassCutMix > 0.001f) {
                float cL = bassCutL2.highpass(bassCutL1.highpass(sL, 200.0f, 0.707f, fs), 200.0f, 0.707f, fs);
                float cR = bassCutR2.highpass(bassCutR1.highpass(sR, 200.0f, 0.707f, fs), 200.0f, 0.707f, fs);
                sL = sL + (cL - sL) * bassCutMix;
                sR = sR + (cR - sR) * bassCutMix;
            }

            // 3) 3-band EQ & Vocal-Center / Side yield separation
            if (std::abs(lowBand - 1.0f) > 0.002f || std::abs(midBand - 1.0f) > 0.002f ||
                std::abs(highBand - 1.0f) > 0.002f || vocalCenterCut > 0.002f || sideCut > 0.002f) {
                float loL = bandLowL.lowpass(sL, 240.0f, 0.707f, fs);
                float loR = bandLowR.lowpass(sR, 240.0f, 0.707f, fs);
                float hiL = bandHighL.highpass(sL, 3600.0f, 0.707f, fs);
                float hiR = bandHighR.highpass(sR, 3600.0f, 0.707f, fs);
                float midL = sL - loL - hiL;
                float midR = sR - loR - hiR;
                if (vocalCenterCut > 0.002f || sideCut > 0.002f) {
                    float m = 0.5f * (midL + midR) * (1.0f - vocalCenterCut * 0.85f);
                    float sd = 0.5f * (midL - midR) * (1.0f - sideCut * 0.85f);
                    midL = m + sd;
                    midR = m - sd;
                }
                sL = loL * lowBand + midL * midBand + hiL * highBand;
                sR = loR * lowBand + midR * midBand + hiR * highBand;
            }

            // 4) Stutter Gate on musical beat grid
            float bNow = static_cast<float>(beatPos + i * beatsPerFrame);
            if (gateDepth > 0.01f) {
                float phase = std::fmod(std::max(0.0f, bNow) * gateDiv, 1.0f);
                float targetG = (phase < gateDuty) ? 1.0f : (1.0f - gateDepth);
                gateLevel += (targetG - gateLevel) * 0.15f;
                sL *= gateLevel;
                sR *= gateLevel;
            } else if (gateLevel < 0.999f) {
                gateLevel += (1.0f - gateLevel) * 0.15f;
                sL *= gateLevel;
                sR *= gateLevel;
            }

            // 5) Bitcrush / Lo-Fi sample-and-hold
            if (crush > 0.01f) {
                float holdSamples = 1.0f + crush * 14.0f;
                crushCounter += 1.0f;
                if (crushCounter >= holdSamples) {
                    crushCounter -= holdSamples;
                    float steps = std::max(4.0f, 256.0f * (1.0f - crush * 0.85f));
                    crushHoldL = std::round(sL * steps) / steps;
                    crushHoldR = std::round(sR * steps) / steps;
                }
                sL = sL + (crushHoldL - sL) * crush;
                sR = sR + (crushHoldR - sR) * crush;
            }

            // 6) Flanger
            if (flangerMix > 0.005f) {
                int fLen = static_cast<int>(flangerL.size());
                flangerL[flangerCursor] = sL;
                flangerR[flangerCursor] = sR;
                float mod = 0.5f + 0.5f * std::sin(static_cast<float>(flangerPhase));
                flangerPhase += flgPhaseStep;
                if (flangerPhase > kTwoPi) flangerPhase -= kTwoPi;
                float dSmp = clampf((0.001f + 0.006f * mod) * fs, 1.0f, static_cast<float>(fLen - 2));
                int rIdx = flangerCursor - static_cast<int>(dSmp);
                if (rIdx < 0) rIdx += fLen;
                sL = sL + (flangerL[rIdx] - sL) * (flangerMix * 0.65f);
                sR = sR + (flangerR[rIdx] - sR) * (flangerMix * 0.65f);
                flangerCursor = (flangerCursor + 1) % fLen;
            }

            // 7) Width & Equal-Power Pan + Fader Gain (applied BEFORE delay/reverb sends so tails ring naturally!)
            float dryL = sL * gain * deckFade;
            float dryR = sR * gain * deckFade;
            if (std::abs(width - 1.0f) > 0.005f) {
                float mid = 0.5f * (dryL + dryR);
                float side = 0.5f * (dryL - dryR) * width;
                dryL = mid + side;
                dryR = mid - side;
            }
            if (std::abs(panAngle) > 0.002f) {
                float pNorm = kPi * 0.25f + panAngle;
                dryL *= std::cos(pNorm) * 1.4142135f;
                dryR *= std::sin(pNorm) * 1.4142135f;
            }

            // 8) Beat-synced Echo Send & Return
            int eLen = static_cast<int>(echoL.size());
            int eRead = echoCursor - echoDelaySamples;
            while (eRead < 0) eRead += eLen;
            float tapL = echoL[eRead];
            float tapR = echoR[eRead];
            echoToneL += (tapL - echoToneL) * toneCoeff;
            echoToneR += (tapR - echoToneR) * toneCoeff;
            float fbL = echoToneL * echoFb;
            float fbR = echoToneR * echoFb;
            if (echoPingPong) {
                echoL[echoCursor] = (sL + sR) * 0.5f * echoSend + fbR;
                echoR[echoCursor] = fbL;
            } else {
                echoL[echoCursor] = sL * echoSend + fbL;
                echoR[echoCursor] = sR * echoSend + fbR;
            }
            echoCursor = (echoCursor + 1) % eLen;

            // 9) Wash Reverb Send & Return
            float revOutL = 0.0f, revOutR = 0.0f;
            if (reverbSend > 0.001f || revFreeze > 0.001f) {
                reverb.process(sL * reverbSend, sR * reverbSend, revSize, revFreeze, revOutL, revOutR);
            }

            // 10) Filtered Noise Riser / Downlifter
            float nz = 0.0f;
            if (noiseLevel > 0.001f) {
                nz = noiseFilter.bandpass(nextNoise(), noiseHz, 1.4f, fs) * noiseLevel;
            }

            float mixedL = (dryL + echoToneL * 0.85f + revOutL + nz) * headroom;
            float mixedR = (dryR + echoToneR * 0.85f + revOutR + nz) * headroom;

            // Soft ceiling protection so summed songs + risers never hard clip
            float absMax = std::max(std::abs(mixedL), std::abs(mixedR));
            if (absMax > 0.92f) {
                float scale = 0.92f + 0.08f * std::tanh((absMax - 0.92f) / 0.08f);
                float ratio = scale / absMax;
                mixedL *= ratio;
                mixedR *= ratio;
            }
            outL[i] = clampf(mixedL, -1.0f, 1.0f);
            outR[i] = clampf(mixedR, -1.0f, 1.0f);
            peak = std::max(peak * 0.999f, absMax);
        }
    }
};

// Native Radix-2 FFT + Hann window for AudioAnalyzer / StreamingTrackAnalyzer speed
void radix2Fft(float* re, float* im, int n) {
    for (int i = 1, j = 0; i < n; ++i) {
        int bit = n >> 1;
        for (; j & bit; bit >>= 1) j ^= bit;
        j ^= bit;
        if (i < j) {
            std::swap(re[i], re[j]);
            std::swap(im[i], im[j]);
        }
    }
    for (int len = 2; len <= n; len <<= 1) {
        float ang = -kTwoPi / static_cast<float>(len);
        float wlenCos = std::cos(ang);
        float wlenSin = std::sin(ang);
        int half = len >> 1;
        for (int i = 0; i < n; i += len) {
            float wCos = 1.0f, wSin = 0.0f;
            for (int j = 0; j < half; ++j) {
                float uRe = re[i + j];
                float uIm = im[i + j];
                float vRe = re[i + j + half] * wCos - im[i + j + half] * wSin;
                float vIm = re[i + j + half] * wSin + im[i + j + half] * wCos;
                re[i + j] = uRe + vRe;
                im[i + j] = uIm + vIm;
                re[i + j + half] = uRe - vRe;
                im[i + j + half] = uIm - vIm;
                float nextCos = wCos * wlenCos - wSin * wlenSin;
                wSin = wCos * wlenSin + wSin * wlenCos;
                wCos = nextCos;
            }
        }
    }
}

}  // namespace
}  // namespace itune_transition

#define TR_JNI(name) Java_com_darkxvenom_itune_audio_TransitionNativeBridge_##name

extern "C" {

JNIEXPORT jlong JNICALL
TR_JNI(nativeCreate)(JNIEnv*, jclass, jint sampleRate) {
    auto* ctx = new itune_transition::DspContext();
    if (sampleRate > 0) ctx->ensure(sampleRate);
    return reinterpret_cast<jlong>(ctx);
}

JNIEXPORT void JNICALL
TR_JNI(nativeDestroy)(JNIEnv*, jclass, jlong handle) {
    delete reinterpret_cast<itune_transition::DspContext*>(handle);
}

JNIEXPORT void JNICALL
TR_JNI(nativeReset)(JNIEnv*, jclass, jlong handle, jboolean keepHistory) {
    auto* ctx = reinterpret_cast<itune_transition::DspContext*>(handle);
    if (ctx) ctx->clearState(keepHistory == JNI_TRUE);
}

JNIEXPORT void JNICALL
TR_JNI(nativeEnsureRate)(JNIEnv*, jclass, jlong handle, jint sampleRate) {
    auto* ctx = reinterpret_cast<itune_transition::DspContext*>(handle);
    if (ctx && sampleRate > 0) ctx->ensure(sampleRate);
}

JNIEXPORT jdouble JNICALL
TR_JNI(nativeGetDelayFrames)(JNIEnv*, jclass, jlong handle) {
    auto* ctx = reinterpret_cast<itune_transition::DspContext*>(handle);
    return ctx ? ctx->currentDelayFrames : 0.0;
}

JNIEXPORT jfloat JNICALL
TR_JNI(nativeProcessPcm16)(
    JNIEnv* env, jclass, jlong handle,
    jobject inputBuf, jint inOffsetBytes,
    jobject outputBuf, jint outOffsetBytes,
    jint frames, jint channels, jfloatArray paramsArr
) {
    auto* ctx = reinterpret_cast<itune_transition::DspContext*>(handle);
    if (!ctx || !inputBuf || !outputBuf || !paramsArr || frames <= 0 || channels <= 0) return 0.0f;
    auto* inBytes = static_cast<uint8_t*>(env->GetDirectBufferAddress(inputBuf));
    auto* outBytes = static_cast<uint8_t*>(env->GetDirectBufferAddress(outputBuf));
    if (!inBytes || !outBytes) return 0.0f;

    float params[itune_transition::P_COUNT]{};
    jsize len = std::min<jsize>(env->GetArrayLength(paramsArr), itune_transition::P_COUNT);
    env->GetFloatArrayRegion(paramsArr, 0, len, params);

    const auto* inSamples = reinterpret_cast<const int16_t*>(inBytes + inOffsetBytes);
    auto* outSamples = reinterpret_cast<int16_t*>(outBytes + outOffsetBytes);

    constexpr int kStack = 512;
    float bufL[kStack], bufR[kStack], resL[kStack], resR[kStack];
    constexpr float kInv32768 = 1.0f / 32768.0f;

    int done = 0;
    while (done < frames) {
        int n = std::min(kStack, frames - done);
        for (int i = 0; i < n; ++i) {
            int f = done + i;
            if (channels >= 2) {
                bufL[i] = static_cast<float>(inSamples[f * channels]) * kInv32768;
                bufR[i] = static_cast<float>(inSamples[f * channels + 1]) * kInv32768;
            } else {
                float m = static_cast<float>(inSamples[f]) * kInv32768;
                bufL[i] = m;
                bufR[i] = m;
            }
        }
        float subParams[itune_transition::P_COUNT];
        std::memcpy(subParams, params, sizeof(subParams));
        subParams[itune_transition::P_BEAT_POS] = params[itune_transition::P_BEAT_POS] + done * params[itune_transition::P_BEATS_PER_FRAME];
        ctx->processFrames(bufL, bufR, resL, resR, n, subParams);
        for (int i = 0; i < n; ++i) {
            int f = done + i;
            if (channels >= 2) {
                outSamples[f * channels] = static_cast<int16_t>(std::lrintf(itune_transition::clampf(resL[i], -1.0f, 1.0f) * 32767.0f));
                outSamples[f * channels + 1] = static_cast<int16_t>(std::lrintf(itune_transition::clampf(resR[i], -1.0f, 1.0f) * 32767.0f));
                for (int c = 2; c < channels; ++c) {
                    outSamples[f * channels + c] = static_cast<int16_t>(inSamples[f * channels + c] * params[itune_transition::P_GAIN]);
                }
            } else {
                float m = 0.5f * (resL[i] + resR[i]);
                outSamples[f] = static_cast<int16_t>(std::lrintf(itune_transition::clampf(m, -1.0f, 1.0f) * 32767.0f));
            }
        }
        done += n;
    }
    return ctx->peak;
}

JNIEXPORT jfloat JNICALL
TR_JNI(nativeProcessPcmFloat)(
    JNIEnv* env, jclass, jlong handle,
    jobject inputBuf, jint inOffsetBytes,
    jobject outputBuf, jint outOffsetBytes,
    jint frames, jint channels, jfloatArray paramsArr
) {
    auto* ctx = reinterpret_cast<itune_transition::DspContext*>(handle);
    if (!ctx || !inputBuf || !outputBuf || !paramsArr || frames <= 0 || channels <= 0) return 0.0f;
    auto* inBytes = static_cast<uint8_t*>(env->GetDirectBufferAddress(inputBuf));
    auto* outBytes = static_cast<uint8_t*>(env->GetDirectBufferAddress(outputBuf));
    if (!inBytes || !outBytes) return 0.0f;

    float params[itune_transition::P_COUNT]{};
    jsize len = std::min<jsize>(env->GetArrayLength(paramsArr), itune_transition::P_COUNT);
    env->GetFloatArrayRegion(paramsArr, 0, len, params);

    const auto* inSamples = reinterpret_cast<const float*>(inBytes + inOffsetBytes);
    auto* outSamples = reinterpret_cast<float*>(outBytes + outOffsetBytes);

    constexpr int kStack = 512;
    float bufL[kStack], bufR[kStack], resL[kStack], resR[kStack];

    int done = 0;
    while (done < frames) {
        int n = std::min(kStack, frames - done);
        for (int i = 0; i < n; ++i) {
            int f = done + i;
            if (channels >= 2) {
                bufL[i] = inSamples[f * channels];
                bufR[i] = inSamples[f * channels + 1];
            } else {
                float m = inSamples[f];
                bufL[i] = m;
                bufR[i] = m;
            }
        }
        float subParams[itune_transition::P_COUNT];
        std::memcpy(subParams, params, sizeof(subParams));
        subParams[itune_transition::P_BEAT_POS] = params[itune_transition::P_BEAT_POS] + done * params[itune_transition::P_BEATS_PER_FRAME];
        ctx->processFrames(bufL, bufR, resL, resR, n, subParams);
        for (int i = 0; i < n; ++i) {
            int f = done + i;
            if (channels >= 2) {
                outSamples[f * channels] = itune_transition::clampf(resL[i], -1.0f, 1.0f);
                outSamples[f * channels + 1] = itune_transition::clampf(resR[i], -1.0f, 1.0f);
                for (int c = 2; c < channels; ++c) {
                    outSamples[f * channels + c] = inSamples[f * channels + c] * params[itune_transition::P_GAIN];
                }
            } else {
                outSamples[f] = itune_transition::clampf(0.5f * (resL[i] + resR[i]), -1.0f, 1.0f);
            }
        }
        done += n;
    }
    return ctx->peak;
}

JNIEXPORT void JNICALL
TR_JNI(nativeMagnitudesFft)(JNIEnv* env, jclass, jfloatArray reArr, jfloatArray imArr, jint n, jfloatArray magOut) {
    if (!reArr || !imArr || !magOut || n <= 0 || (n & (n - 1)) != 0) return;
    std::vector<float> re(static_cast<size_t>(n));
    std::vector<float> im(static_cast<size_t>(n), 0.0f);
    env->GetFloatArrayRegion(reArr, 0, n, re.data());
    env->GetFloatArrayRegion(imArr, 0, n, im.data());
    itune_transition::radix2Fft(re.data(), im.data(), n);
    int bins = std::min<int>(n / 2 + 1, env->GetArrayLength(magOut));
    std::vector<float> mag(static_cast<size_t>(bins));
    for (int k = 0; k < bins; ++k) {
        mag[k] = std::sqrt(re[k] * re[k] + im[k] * im[k]);
    }
    env->SetFloatArrayRegion(magOut, 0, bins, mag.data());
}

}  // extern "C"
