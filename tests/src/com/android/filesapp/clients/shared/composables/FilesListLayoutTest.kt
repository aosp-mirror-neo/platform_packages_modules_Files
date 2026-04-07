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

import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.clients.shared.ui.LocalWindowSizeClass
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.SortDirection
import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
class FilesListLayoutTest {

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
            Directory(
                id = ItemId("mock_source", "1", 0),
                displayName = "Documents",
                parent = placeholderRoot,
                lastModifiedMs = System.currentTimeMillis(),
            ),
            File(
                id = ItemId("mock_source", "2", 0),
                displayName = "report.pdf",
                parent = placeholderRoot,
                mimeType = "application/pdf",
                size = 1500 * 1024,
                lastModifiedMs = System.currentTimeMillis() - 1000 * 60 * 60 * 24,
            ),
        )

    @Test
    fun items_areDisplayed() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalWindowSizeClass provides
                    WindowSizeClass.calculateFromSize(DpSize(400.dp, 800.dp)),
                LocalClock provides fixedClock,
            ) {
                FilesListLayout(
                    items = testItems,
                    onItemClick = {},
                    sortColumn = Column.NAME,
                    sortDirection = SortDirection.ASCENDING,
                    onHeaderClicked = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Documents").assertExists()
        composeTestRule.onNodeWithText("report.pdf").assertExists()
    }

    @Test
    fun expandedMode_displaysExtraColumns() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalWindowSizeClass provides
                    WindowSizeClass.calculateFromSize(DpSize(900.dp, 800.dp)),
                LocalClock provides fixedClock,
            ) {
                FilesListLayout(
                    items = testItems,
                    onItemClick = {},
                    sortColumn = Column.NAME,
                    sortDirection = SortDirection.ASCENDING,
                    onHeaderClicked = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Name").assertExists()
        composeTestRule.onNodeWithText("Type").assertExists()
        composeTestRule.onNodeWithText("Size").assertExists()
        composeTestRule.onNodeWithText("Modified").assertExists()
    }

    @Test
    fun compactMode_displaysOnlyNameColumn() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalWindowSizeClass provides
                    WindowSizeClass.calculateFromSize(DpSize(400.dp, 800.dp)),
                LocalClock provides fixedClock,
            ) {
                FilesListLayout(
                    items = testItems,
                    onItemClick = {},
                    sortColumn = Column.NAME,
                    sortDirection = SortDirection.ASCENDING,
                    onHeaderClicked = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Name").assertExists()
        composeTestRule.onNodeWithText("Type").assertDoesNotExist()
    }

    @Test
    fun headerClick_triggersCallback() {
        var clickedColumn: Column? = null
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalWindowSizeClass provides
                    WindowSizeClass.calculateFromSize(DpSize(400.dp, 800.dp)),
                LocalClock provides fixedClock,
            ) {
                FilesListLayout(
                    items = testItems,
                    onItemClick = {},
                    sortColumn = Column.NAME,
                    sortDirection = SortDirection.ASCENDING,
                    onHeaderClicked = { clickedColumn = it },
                )
            }
        }

        composeTestRule.onNodeWithText("Name").performClick()
        assertThat(clickedColumn).isEqualTo(Column.NAME)
    }

    @Test
    fun headerNotClickable_whenCallbackNull() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalWindowSizeClass provides
                    WindowSizeClass.calculateFromSize(DpSize(400.dp, 800.dp)),
                LocalClock provides fixedClock,
            ) {
                FilesListLayout(
                    items = testItems,
                    onItemClick = {},
                    sortColumn = Column.NAME,
                    sortDirection = SortDirection.ASCENDING,
                    // onHeaderClicked is null by default
                )
            }
        }

        composeTestRule.onNodeWithText("Name").assertHasNoClickAction()
    }

    @Test
    fun itemClick_triggersCallback() {
        var clickedItem: Item? = null
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalWindowSizeClass provides
                    WindowSizeClass.calculateFromSize(DpSize(400.dp, 800.dp)),
                LocalClock provides fixedClock,
            ) {
                FilesListLayout(
                    items = testItems,
                    onItemClick = { clickedItem = it },
                    sortColumn = Column.NAME,
                    sortDirection = SortDirection.ASCENDING,
                    onHeaderClicked = {},
                )
            }
        }

        composeTestRule.onNodeWithText("Documents").performClick()
        assertThat(clickedItem).isEqualTo(testItems[0])
    }
}
