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
/*
 * itune_fx.h: what a module's native audio processor exports, so iTune can run it in the mixer
 *
 * a code module (an apk signed with iTune's key, see the wiki) can bring a shared library that
 * exports one function, ITUNE_FX_processors. iTune lists every processor it returns in the add
 * plugin sheet under the module's name, draws its knobs from the params, and runs it on the
 * playback thread like any built-in effect.
 *
 * threads: create, destroy and the first set_params happen on iTune's worker thread; reset,
 * set_params, process, process_all and bitstream on the playback thread. each instance is only
 * ever used by one thread at a time. process must not block, lock or allocate.
 */
#ifndef ITUNE_FX_H
#define ITUNE_FX_H

#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define ITUNE_FX_ABI 1

/* how a knob moves between its ends */
#define ITUNE_FX_LINEAR 0
#define ITUNE_FX_LOG 1
#define ITUNE_FX_INT 2
#define ITUNE_FX_CHOICE 3
#define ITUNE_FX_TOGGLE 4

/* process_all gets every channel of the song in one call, instead of process per stereo pair;
   an object decoder that needs the whole bed sets this */
#define ITUNE_FX_ALL_CHANNELS 1
/* bitstream gets each encoded frame of the song (e-ac-3 and the like), in order, before its decoded
   audio reaches process_all; frame k's audio is the k-th run of that codec's frame length after a reset */
#define ITUNE_FX_BITSTREAM 2
/* only reshapes left against right, so iTune skips it on mono lanes (centre, lfe) */
#define ITUNE_FX_STEREO_ONLY 4
/* has a tail worth drawing; iTune renders its impulse response for the decay picture */
#define ITUNE_FX_SHOWS_TAIL 8

typedef struct ITUNE_FX_param {
    const char* id;
    const char* name;
    const char* unit;
    float min;
    float max;
    float def;
    int scale;
    /* choice names split by '|', or null */
    const char* choices;
} ITUNE_FX_param;

typedef struct ITUNE_FX_meter {
    const char* id;
    const char* name;
    const char* unit;
    float min;
    float max;
} ITUNE_FX_meter;

typedef struct ITUNE_FX_processor {
    /* ITUNE_FX_ABI */
    int abi;
    const char* id;
    const char* name;
    const char* category;
    const char* description;
    int param_count;
    const ITUNE_FX_param* params;
    int meter_count;
    const ITUNE_FX_meter* meters;
    int flags;

    /* [channels] is the song's channel count; null when it can't run here */
    void* (*create)(double rate, int max_block, int channels);
    void (*destroy)(void* self);
    /* forget all held audio: a seek or a new song */
    void (*reset)(void* self);
    /* every knob, in params order, already within range */
    void (*set_params)(void* self, const float* values);
    /* one stereo pair in place; a mono lane comes as the same signal on both */
    void (*process)(void* self, float* left, float* right, int frames);
    /* with ITUNE_FX_ALL_CHANNELS: every channel in android's order, in place; may be null otherwise */
    void (*process_all)(void* self, float** channels, int count, int frames);
    /* with ITUNE_FX_BITSTREAM: one encoded frame and its presentation time; may be null otherwise */
    void (*bitstream)(void* self, const uint8_t* data, int size, int64_t time_us);
    /* samples the output trails the input by; may be null for none */
    int (*latency)(void* self);
    /* one value per meter; may be null */
    void (*read_meters)(void* self, float* out);
} ITUNE_FX_processor;

/* the one function the library exports */
typedef const ITUNE_FX_processor* const* (*ITUNE_FX_processors_fn)(int* count);
#define ITUNE_FX_ENTRY "ITUNE_FX_processors"

#ifdef __cplusplus
}
#endif

#endif
