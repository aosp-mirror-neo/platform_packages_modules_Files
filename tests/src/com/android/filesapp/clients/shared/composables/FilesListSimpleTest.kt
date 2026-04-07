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

package com.android.filesapp.clients.shared.composables

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FilesListSimpleTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val fixedClock = Clock.fixed(Instant.EPOCH, ZoneId.of("UTC"))

    private val placeholderRoot =
        Root(
            id = ItemId("test", "root", 0),
            displayName = "Test Root",
            totalBytes = 0,
            availableBytes = 0,
        )

    private val testItems =
        listOf(
            File(
                id = ItemId("test", "1", 0),
                displayName = "doc.pdf",
                parent = placeholderRoot,
                mimeType = "application/pdf",
                size = 100,
                lastModifiedMs = 0,
            ),
            File(
                id = ItemId("test", "2", 0),
                displayName = "image.png",
                parent = placeholderRoot,
                mimeType = "image/png",
                size = 200,
                lastModifiedMs = 0,
            ),
        )

    @Test
    fun items_areDisplayed() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                FilesListSimple(items = testItems, onItemClick = {})
            }
        }

        composeTestRule.onNodeWithText("doc.pdf").assertExists()
        composeTestRule.onNodeWithText("image.png").assertExists()
    }

    @Test
    fun itemClick_triggersCallback() {
        var clickedItem: Item? = null
        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                FilesListSimple(items = testItems, onItemClick = { clickedItem = it })
            }
        }

        composeTestRule.onNodeWithText("doc.pdf").performClick()
        assertThat(clickedItem).isEqualTo(testItems[0])
    }
}
