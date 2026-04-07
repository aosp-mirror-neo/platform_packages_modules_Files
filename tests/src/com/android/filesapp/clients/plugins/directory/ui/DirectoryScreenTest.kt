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

package com.android.filesapp.clients.plugins.directory.ui

import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.ui.LocalWindowSizeClass
import com.android.filesapp.tests.HiltTestActivity
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class DirectoryScreenTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule(activityClass = HiltTestActivity::class.java)

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun directoryScreen_rendersItemsFromViewModel() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalWindowSizeClass provides
                    WindowSizeClass.calculateFromSize(DpSize(400.dp, 800.dp))
            ) {
                DirectoryScreen()
            }
        }

        // Items from DirectoryViewModel: Documents, Pictures, Music, vacation.jpg, report.pdf,
        // song.mp3
        composeTestRule.onNodeWithText("Documents").assertExists()
        composeTestRule.onNodeWithText("Pictures").assertExists()
        composeTestRule.onNodeWithText("Music").assertExists()
        composeTestRule.onNodeWithText("vacation.jpg").assertExists()
        composeTestRule.onNodeWithText("report.pdf").assertExists()
        composeTestRule.onNodeWithText("song.mp3").assertExists()
    }
}
