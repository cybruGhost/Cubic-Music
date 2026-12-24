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
// an effect's impulse response, measured for the decay picture
#pragma once

#include <string>
#include <vector>

namespace fx {

// [points] slices of (whole, bass, middle, treble) level in db, then the four decay times in seconds (-1 when it never fades enough to tell)
std::vector<float> renderTail(const std::string& type, const std::string& source, const std::vector<std::string>& vars,
                              const std::vector<float>& values, int rate, float seconds, int points);

}  // namespace fx
