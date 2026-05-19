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

package com.android.filesapp.shared

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.FormattedLastModified
import com.android.filesapp.clients.shared.composables.FormattedSize
import com.android.filesapp.clients.shared.composables.FormattedTimeSinceLastModified
import com.android.filesapp.clients.shared.composables.FormattedType
import com.android.filesapp.clients.shared.composables.Icon
import com.android.filesapp.clients.shared.composables.IconTint
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import com.android.filesapp.tests.helpers.createTestDirectory
import com.android.filesapp.tests.helpers.createTestFile
import com.android.filesapp.tests.helpers.createTestRoot
import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ItemTest {

    @get:Rule val composeTestRule = createComposeRule()

    // Fixed time for testing.
    private val fixedNow = LocalDateTime.of(2026, 2, 15, 12, 0, 0)
    private val fixedClock = Clock.fixed(fixedNow.toInstant(ZoneOffset.UTC), ZoneId.of("UTC"))

    // Convenience extension method
    private val LocalDateTime.epochMillis: Long
        get() = this.toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test
    fun file_composables_renderCorrectly() {
        val file =
            createTestFile(
                id = "1",
                displayName = "test.pdf",
                mimeType = MimeType.File.Type("application", "pdf"),
                size = 1024 * 1024,
                lastModifiedMs = fixedNow.epochMillis,
            )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                val icon = file.Icon()
                val tint = file.IconTint()
                assertThat(icon).isEqualTo(Icons.AutoMirrored.Filled.InsertDriveFile)

                Text(file.FormattedType())
                Text(file.FormattedSize())
            }
        }

        composeTestRule.onNodeWithText("pdf").assertExists()
        composeTestRule.onNodeWithText("1.0 MB").assertExists()
    }

    @Test
    fun directory_composables_renderCorrectly() {
        val directory =
            createTestDirectory(
                id = "2",
                displayName = "Documents",
                lastModifiedMs = fixedNow.epochMillis,
            )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                val icon = directory.Icon()
                val tint = directory.IconTint()
                assertThat(icon).isEqualTo(Icons.Filled.Folder)

                Text(directory.FormattedType())
                Text(directory.FormattedSize())
            }
        }

        composeTestRule.onNodeWithStringResId(R.string.folder_type).assertExists()
        composeTestRule.onNodeWithStringResId(R.string.empty_size).assertExists()
    }

    @Test
    fun root_composables_renderCorrectly() {
        val root =
            createTestRoot(totalBytes = 1000L * 1000 * 100, availableBytes = 1000L * 1000 * 50)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                val icon = root.Icon()
                val tint = root.IconTint()
                assertThat(icon).isEqualTo(Icons.Filled.Dns)

                Text(root.FormattedType())
                Text(root.FormattedSize())
            }
        }

        composeTestRule.onNodeWithStringResId(R.string.root_type).assertExists()
        // 50.0 MB free of 100.0 MB
        composeTestRule.onNodeWithText("free of", substring = true).assertExists()
        composeTestRule.onNodeWithText("50", substring = true).assertExists()
        composeTestRule.onNodeWithText("100", substring = true).assertExists()
    }

    @Test
    fun formattedLastModified_rendersCorrectly() {
        // Override the system timezone to be able to verify the rendered time.
        val originalTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

        val todayItem =
            createTestDirectory(
                id = "1",
                displayName = "Today",
                lastModifiedMs = fixedNow.minusHours(2).epochMillis,
            )
        val yesterdayItem =
            createTestDirectory(
                id = "2",
                displayName = "Yesterday",
                lastModifiedMs = fixedNow.minusDays(1).epochMillis,
            )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                Column {
                    Text(todayItem.FormattedLastModified())
                    Text(yesterdayItem.FormattedLastModified())
                }
            }
        }

        composeTestRule.onNodeWithText("10:00 AM", ignoreCase = true).assertExists()
        composeTestRule.onNodeWithText("Feb 14, 2026", ignoreCase = true).assertExists()

        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun formattedTimeSinceLastModified_rendersCorrectly() {
        val justNowItem =
            createTestDirectory(
                id = "1",
                displayName = "Just Now",
                lastModifiedMs = fixedNow.minusSeconds(30).epochMillis,
            )
        val minutesAgoItem =
            createTestDirectory(
                id = "2",
                displayName = "Minutes",
                lastModifiedMs = fixedNow.minusMinutes(10).epochMillis,
            )
        val hoursAgoItem =
            createTestDirectory(
                id = "3",
                displayName = "Hours",
                lastModifiedMs = fixedNow.minusHours(5).epochMillis,
            )
        val yesterdayItem =
            createTestDirectory(
                id = "4",
                displayName = "Yesterday",
                lastModifiedMs = fixedNow.minusDays(1).epochMillis,
            )
        val daysAgoItem =
            createTestDirectory(
                id = "5",
                displayName = "Days",
                lastModifiedMs = fixedNow.minusDays(3).epochMillis,
            )
        val monthsAgoItem =
            createTestDirectory(
                id = "6",
                displayName = "Months",
                lastModifiedMs = fixedNow.minusDays(65).epochMillis,
            )
        val yearsAgoItem =
            createTestDirectory(
                id = "7",
                displayName = "Years",
                lastModifiedMs = fixedNow.minusYears(1).epochMillis,
            )

        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                Column {
                    Text(justNowItem.FormattedTimeSinceLastModified())
                    Text(minutesAgoItem.FormattedTimeSinceLastModified())
                    Text(hoursAgoItem.FormattedTimeSinceLastModified())
                    Text(yesterdayItem.FormattedTimeSinceLastModified())
                    Text(daysAgoItem.FormattedTimeSinceLastModified())
                    Text(monthsAgoItem.FormattedTimeSinceLastModified())
                    Text(yearsAgoItem.FormattedTimeSinceLastModified())
                }
            }
        }

        composeTestRule.onNodeWithStringResId(R.string.time_ago_just_now).assertExists()
        composeTestRule.onNodeWithText("10m ago").assertExists()
        composeTestRule.onNodeWithText("5h ago").assertExists()
        composeTestRule.onNodeWithStringResId(R.string.time_ago_yesterday).assertExists()
        composeTestRule.onNodeWithText("3 days ago").assertExists()
        composeTestRule.onNodeWithText("2 months ago").assertExists()
        composeTestRule.onNodeWithText("1 year ago").assertExists()
    }
}
