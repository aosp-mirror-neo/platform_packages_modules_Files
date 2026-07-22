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

package com.android.filesapp.clients.shared.composables.adaptablefilelist.compact

import android.content.Context
import android.text.format.Formatter
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.adaptablefilelist.ListItemScope
import com.android.filesapp.clients.shared.composables.fileview.ItemSelectionState
import com.android.filesapp.clients.shared.composables.fileview.interaction.ItemIntent
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.ParentQueryable
import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class CompactRowTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val zoneId = ZoneId.of("UTC")
    private val fixedClock = Clock.fixed(Instant.parse("2026-04-17T10:00:00Z"), zoneId)

    private val testItem =
        File(
            id = ItemId(DataSourceName("source"), "1", 0),
            displayName = "test_file.txt",
            size = 1024L,
            lastModifiedMs = fixedClock.millis(),
            mimeType = MimeType.File.Type("text", "plain"),
            capabilities = ItemCapabilities.with(parentQueryable = ParentQueryable { mock() }),
        )

    private fun createTestScope(
        item: Item = testItem,
        selectionState: ItemSelectionState = ItemSelectionState.None,
        isFirst: Boolean = false,
        isLast: Boolean = false,
        onIntentHandler: (ItemIntent) -> Unit = {},
    ): ListItemScope =
        object : ListItemScope {
            override val item: Item = item
            override val selectionState = mutableStateOf(selectionState)
            override val isFirst: Boolean = isFirst
            override val isLast: Boolean = isLast
            override val onIntent = onIntentHandler
        }

    @Test
    fun displayName_isDisplayed() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                with(createTestScope()) { CompactRow() }
            }
        }

        composeTestRule.onNodeWithText("test_file.txt").assertExists()
    }

    @Test
    fun subtitle_isDisplayed() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                with(createTestScope()) { CompactRow() }
            }
        }

        val timePattern = context.getString(R.string.last_modified_time)
        val expectedTime =
            LocalDateTime.now(fixedClock).format(DateTimeFormatter.ofPattern(timePattern))

        // We check for "txt" and the formatted size and the date, targeting the specific subtitle
        // pattern.
        val expectedSize = Formatter.formatShortFileSize(context, 1024L)
        val expectedSubtitle = "txt • $expectedSize • $expectedTime"

        composeTestRule.onNodeWithText(expectedSubtitle).assertExists()
    }

    @Test
    fun subtitle_directory_showsFolderAndDate() {
        val directoryItem =
            Directory(
                id = ItemId(DataSourceName("source"), "2", 0),
                displayName = "test_dir",
                lastModifiedMs = fixedClock.millis(),
                capabilities = ItemCapabilities.with(parentQueryable = ParentQueryable { mock() }),
            )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                with(createTestScope(item = directoryItem)) { CompactRow() }
            }
        }

        val folderText = context.getString(R.string.folder_type)
        val timePattern = context.getString(R.string.last_modified_time)
        val expectedTime =
            LocalDateTime.now(fixedClock).format(DateTimeFormatter.ofPattern(timePattern))

        composeTestRule.onNodeWithText(folderText, substring = true).assertExists()
        composeTestRule.onNodeWithText(expectedTime, substring = true).assertExists()
        // Size should be omitted for directories
        composeTestRule.onNodeWithText(context.getString(R.string.empty_size)).assertDoesNotExist()
    }

    @Test
    fun touchTapOnThumbnail_triggersRangeToggle() {
        var receivedIntent: ItemIntent? = null

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                with(createTestScope(onIntentHandler = { receivedIntent = it })) { CompactRow() }
            }
        }

        // Thumbnail is identified by its test tag or its container
        composeTestRule.onNodeWithTag("thumbnail_image").performTouchInput { click() }

        assertThat(receivedIntent).isEqualTo(ItemIntent.RangeToggle)
    }

    @Test
    fun touchTapOnRow_triggersToggleOrActivate() {
        var receivedIntent: ItemIntent? = null

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                with(createTestScope(onIntentHandler = { receivedIntent = it })) { CompactRow() }
            }
        }

        composeTestRule.onNodeWithText("test_file.txt").performTouchInput { click() }

        assertThat(receivedIntent).isEqualTo(ItemIntent.ToggleOrActivate)
    }

    @Test
    fun touchLongPress_triggersRangeToggle() {
        var receivedIntent: ItemIntent? = null

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                with(createTestScope(onIntentHandler = { receivedIntent = it })) { CompactRow() }
            }
        }

        composeTestRule.onNodeWithText("test_file.txt").performTouchInput { longClick() }

        assertThat(receivedIntent).isEqualTo(ItemIntent.RangeToggle)
    }

    @Test
    fun mouseClickOnThumbnail_triggersRangeToggle() {
        var receivedIntent: ItemIntent? = null

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                with(createTestScope(onIntentHandler = { receivedIntent = it })) { CompactRow() }
            }
        }

        composeTestRule.onNodeWithTag("thumbnail_image").performMouseInput { click() }

        assertThat(receivedIntent).isEqualTo(ItemIntent.RangeToggle)
    }

    @Test
    fun mouseClickOnRow_triggersSingleSelect() {
        var receivedIntent: ItemIntent? = null

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                with(createTestScope(onIntentHandler = { receivedIntent = it })) { CompactRow() }
            }
        }

        composeTestRule.onNodeWithText("test_file.txt").performMouseInput { click() }

        assertThat(receivedIntent).isEqualTo(ItemIntent.SingleSelect)
    }

    @Test
    fun mouseDoubleClick_triggersActivate() {
        var intents = mutableListOf<ItemIntent>()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                with(createTestScope(onIntentHandler = { intents.add(it) })) { CompactRow() }
            }
        }

        composeTestRule.onNodeWithText("test_file.txt").performMouseInput { doubleClick() }

        assertThat(intents).contains(ItemIntent.Activate)
    }
}
