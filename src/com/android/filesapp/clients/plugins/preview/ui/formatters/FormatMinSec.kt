/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.filesapp.clients.plugins.preview.ui.formatters

import java.util.Locale

/**
 * Formats a millisecond duration for the media scrubber: `m:ss` under an hour (e.g. `65_000` →
 * `"1:05"`) and `h:mm:ss` at or above it (e.g. `4_500_000` → `"1:15:00"`), matching how media
 * players conventionally display elapsed time. Leading units are not zero-padded; negative inputs
 * clamp to `"0:00"`.
 *
 * [Locale.US] is intentional and must not be localized: this is a numeric time-position readout
 * (like every video player's `1:05 / 2:05`), so it needs stable ASCII digits and a `:` separator
 * regardless of device locale. It deliberately avoids DateUtils.formatElapsedTime, which forces
 * two-digit minutes (`01:05`) and takes seconds not millis.
 *
 * @param timeMs Duration or position in milliseconds.
 */
fun formatMinSec(timeMs: Long): String {
    if (timeMs < 0) return "0:00"
    val totalSeconds = timeMs / 1000
    val seconds = totalSeconds % 60
    val minutes = (totalSeconds / 60) % 60
    val hours = totalSeconds / 3600

    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
