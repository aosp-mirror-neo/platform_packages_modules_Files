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

package com.android.filesapp.clients.plugins.preview.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.preview.data.VideoPlayerUiState
import com.android.filesapp.clients.plugins.preview.ui.formatters.formatMinSec
import com.android.filesapp.clients.shared.input.MouseInputHandler
import com.android.filesapp.clients.shared.input.TouchInputHandler
import com.android.filesapp.clients.shared.input.pointerGestures
import com.android.filesapp.clients.shared.theme.spacing
import kotlinx.coroutines.delay

private const val CONTROLS_AUTO_HIDE_MS = 3_000L

/**
 * Renders a video surface with a tap-to-toggle controls overlay. A pure state-and-events
 * composable: it binds the given [player] to a [PlayerView] surface and reports control
 * interactions upward, but does not create, control, or release the player — [PreviewViewModel]
 * owns that.
 *
 * @param state Current control UI state (play/pause, mute, buffering, error, position, duration).
 * @param player The player to bind to the surface, or `null` to show no video (e.g. before the
 *   active player for this page is ready).
 * @param onPlayPauseToggle Invoked when the user taps play/pause.
 * @param onMuteToggle Invoked when the user taps mute.
 * @param onSeekChanged Invoked continuously while scrubbing, with the new position in milliseconds.
 * @param onSeekFinished Invoked when the scrub gesture ends and the seek should be committed.
 */
@Composable
fun CustomVideoPlayer(
    state: VideoPlayerUiState,
    player: Player?,
    onPlayPauseToggle: () -> Unit,
    onMuteToggle: () -> Unit,
    onSeekChanged: (Long) -> Unit,
    onSeekFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showControls by remember { mutableStateOf(true) }
    var isScrubbing by remember { mutableStateOf(false) }
    var interactionTrigger by remember { mutableIntStateOf(0) }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    // Auto-hide after inactivity while playing. Suppressed while the user is scrubbing or
    // hovering the controls, so they're never hidden mid-interaction. The effect is keyed on
    // interactionTrigger so each control interaction restarts the timer.
    LaunchedEffect(showControls, state.isPlaying, isHovered, isScrubbing, interactionTrigger) {
        if (showControls && state.isPlaying && !isHovered && !isScrubbing) {
            delay(CONTROLS_AUTO_HIDE_MS)
            showControls = false
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerGestures(
                    touch = TouchInputHandler(onTap = { showControls = !showControls }),
                    mouse = MouseInputHandler(onSingleClick = { showControls = !showControls }),
                )
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setKeepContentOnPlayerReset(false)
                }
            },
            update = { it.player = player },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize(),
        )

        VideoControlsTheme {
            when {
                state.hasError -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.preview_video_playback_error),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                state.isBuffering -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter).hoverable(interactionSource),
            ) {
                VideoControlsOverlay(
                    isPlaying = state.isPlaying,
                    isMuted = state.isMuted,
                    currentTimeMs = state.currentTimeMs,
                    totalDurationMs = state.totalDurationMs,
                    seekEnabled = state.totalDurationMs > 0,
                    onPlayPauseToggle = {
                        interactionTrigger++
                        onPlayPauseToggle()
                    },
                    onMuteToggle = {
                        interactionTrigger++
                        onMuteToggle()
                    },
                    onSeekChanged = {
                        isScrubbing = true
                        interactionTrigger++
                        onSeekChanged(it.toLong())
                    },
                    onSeekFinished = {
                        isScrubbing = false
                        interactionTrigger++
                        onSeekFinished()
                    },
                )
            }
        }
    }
}

/**
 * Stateless controls overlay: play/pause, mute, elapsed/total timestamp, and a seek slider. Renders
 * the values it is given and emits events; holds no playback state of its own. Expects to be
 * composed within a dark [MaterialTheme] context so its semantic colors read light-on-dark over the
 * video.
 */
@Composable
fun VideoControlsOverlay(
    isPlaying: Boolean,
    isMuted: Boolean,
    currentTimeMs: Long,
    totalDurationMs: Long,
    seekEnabled: Boolean,
    onPlayPauseToggle: () -> Unit,
    onMuteToggle: () -> Unit,
    onSeekChanged: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors =
                            listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.scrim.copy(alpha = 0.8f),
                            )
                    )
                )
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(
                    horizontal = MaterialTheme.spacing.small4,
                    vertical = MaterialTheme.spacing.medium5,
                )
                // Absorbs taps/clicks on the controls so they don't propagate to the surface
                // behind, which would toggle the controls' visibility off. Intentionally has no
                // handlers — its only job is to consume the gesture.
                .pointerGestures()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onPlayPauseToggle) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription =
                        stringResource(
                            if (isPlaying) R.string.preview_video_pause
                            else R.string.preview_video_play
                        ),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }

            Text(
                text =
                    stringResource(
                        R.string.preview_video_time_progress,
                        formatMinSec(currentTimeMs),
                        formatMinSec(totalDurationMs),
                    ),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
            )

            IconButton(onClick = onMuteToggle) {
                Icon(
                    imageVector =
                        if (isMuted) Icons.AutoMirrored.Filled.VolumeOff
                        else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription =
                        stringResource(
                            if (isMuted) R.string.preview_video_unmute
                            else R.string.preview_video_mute
                        ),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        val positionDescription =
            stringResource(
                R.string.preview_video_position,
                formatMinSec(currentTimeMs),
                formatMinSec(totalDurationMs),
            )
        val maxMs = totalDurationMs.toFloat().coerceAtLeast(1f)
        Slider(
            value = currentTimeMs.toFloat().coerceIn(0f, maxMs),
            valueRange = 0f..maxMs,
            onValueChange = onSeekChanged,
            onValueChangeFinished = onSeekFinished,
            enabled = seekEnabled,
            colors =
                SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.onSurface,
                    activeTrackColor = MaterialTheme.colorScheme.onSurface,
                    inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                ),
            modifier =
                Modifier.fillMaxWidth().semantics { contentDescription = positionDescription },
        )
    }
}
