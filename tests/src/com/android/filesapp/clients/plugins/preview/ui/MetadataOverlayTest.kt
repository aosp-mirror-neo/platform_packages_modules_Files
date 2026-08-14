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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.tests.extensions.onNodeWithContentDescriptionResId
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.File
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class MetadataOverlayTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val testClock = Clock.fixed(Instant.parse("2026-06-19T10:00:00Z"), ZoneId.of("UTC"))

    private val testFile = File(
        id = ItemId(DataSourceName("test_source"), "test/path/file.txt", 0),
        displayName = "file.txt",
        lastModifiedMs = Instant.parse("2026-06-18T12:00:00Z").toEpochMilli(),
        size = 2048L,
        mimeType = MimeType.File("text/plain")
    )

    @Test
    fun metadataOverlay_collapsedByDefault_showsFileInfo() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides testClock) {
                MetadataOverlay(
                    activeItem = testFile,
                    expanded = false,
                    onExpandedChange = {}
                )
            }
        }

        composeTestRule.onNodeWithStringResId(R.string.preview_metadata_header_title).assertIsDisplayed()

        composeTestRule.onNodeWithStringResId(R.string.column_name).assertDoesNotExist()
        composeTestRule.onNodeWithStringResId(R.string.column_size).assertDoesNotExist()
    }

    @Test
    fun metadataOverlay_clicksHeader_expandsAndShowsMetadata() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides testClock) {
                var expanded by remember { mutableStateOf(false) }
                MetadataOverlay(
                    activeItem = testFile,
                    expanded = expanded,
                    onExpandedChange = { expanded = it }
                )
            }
        }

        composeTestRule.onNodeWithContentDescriptionResId(R.string.expand).performClick()

        composeTestRule.onNodeWithStringResId(R.string.column_name).assertIsDisplayed()
        composeTestRule.onNodeWithStringResId(R.string.column_type).assertIsDisplayed()
        composeTestRule.onNodeWithStringResId(R.string.column_size).assertIsDisplayed()
        composeTestRule.onNodeWithStringResId(R.string.column_modified).assertIsDisplayed()

        composeTestRule.onNodeWithText("file.txt").assertIsDisplayed()
    }
}
