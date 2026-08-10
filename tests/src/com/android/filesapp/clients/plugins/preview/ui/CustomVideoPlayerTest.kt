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

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.preview.data.VideoPlayerUiState
import com.android.filesapp.clients.plugins.preview.ui.formatters.formatMinSec
import com.android.filesapp.tests.extensions.onNodeWithContentDescriptionResId
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Pure-view tests for [CustomVideoPlayer] — driven entirely by state, with no real player. */
@RunWith(AndroidJUnit4::class)
class CustomVideoPlayerTest {

    @get:Rule val composeTestRule = createComposeRule()

    private fun setContent(
        state: VideoPlayerUiState,
        onPlayPause: () -> Unit = {},
        onMute: () -> Unit = {},
    ) {
        composeTestRule.setContent {
            CustomVideoPlayer(
                state = state,
                player = null, // the view layer needs no real player
                onPlayPauseToggle = onPlayPause,
                onMuteToggle = onMute,
                onSeekChanged = {},
                onSeekFinished = {},
            )
        }
    }

    private fun positionDescription(currentMs: Long, totalMs: Long): String {
        val context: Context = ApplicationProvider.getApplicationContext()
        return context.getString(
            R.string.preview_video_position,
            formatMinSec(currentMs),
            formatMinSec(totalMs),
        )
    }

    @Test
    fun showsPlayIcon_whenPaused() {
        setContent(VideoPlayerUiState(isPlaying = false))
        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.preview_video_play)
            .assertIsDisplayed()
    }

    @Test
    fun showsPauseIcon_whenPlaying() {
        setContent(VideoPlayerUiState(isPlaying = true))
        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.preview_video_pause)
            .assertIsDisplayed()
    }

    @Test
    fun showsUnmuteIcon_whenMuted() {
        setContent(VideoPlayerUiState(isMuted = true))
        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.preview_video_unmute)
            .assertIsDisplayed()
    }

    @Test
    fun rendersTimestampFromState() {
        setContent(VideoPlayerUiState(currentTimeMs = 65_000, totalDurationMs = 125_000))
        composeTestRule.onNodeWithText("1:05 / 2:05").assertIsDisplayed()
    }

    @Test
    fun tappingPlayPause_firesCallback() {
        var clicked = false
        setContent(VideoPlayerUiState(isPlaying = false), onPlayPause = { clicked = true })
        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.preview_video_play)
            .performClick()
        assertTrue(clicked)
    }

    @Test
    fun tappingMute_firesCallback() {
        var clicked = false
        setContent(VideoPlayerUiState(isMuted = false), onMute = { clicked = true })
        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.preview_video_mute)
            .performClick()
        assertTrue(clicked)
    }

    @Test
    fun seekBar_disabledWhenDurationUnknown() {
        setContent(VideoPlayerUiState(currentTimeMs = 0, totalDurationMs = 0))
        composeTestRule.onNodeWithContentDescription(positionDescription(0, 0)).assertIsNotEnabled()
    }

    @Test
    fun seekBar_enabledOnceDurationKnown() {
        setContent(VideoPlayerUiState(currentTimeMs = 0, totalDurationMs = 60_000))
        composeTestRule
            .onNodeWithContentDescription(positionDescription(0, 60_000))
            .assertIsEnabled()
    }
}
