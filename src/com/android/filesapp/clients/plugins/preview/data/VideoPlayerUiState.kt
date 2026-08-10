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
package com.android.filesapp.clients.plugins.preview.data

/**
 * Immutable UI state for the video controls
 *
 * @property isPlaying Whether playback is currently active (drives the play/pause icon).
 * @property isMuted Whether audio is muted (drives the mute icon).
 * @property isBuffering Whether the player is currently buffering (drives the loading indicator).
 * @property hasError Whether playback failed (e.g. preparation error or an invalid source), used to
 *   show a failure message instead of hanging.
 * @property currentTimeMs Current playback position in milliseconds (drives the seekbar and
 *   timestamp).
 * @property totalDurationMs Total media duration in milliseconds; `0` until the player reports
 *   READY.
 */
data class VideoPlayerUiState(
    val isPlaying: Boolean = false,
    val isMuted: Boolean = false,
    val isBuffering: Boolean = false,
    val hasError: Boolean = false,
    val currentTimeMs: Long = 0L,
    val totalDurationMs: Long = 0L,
)
