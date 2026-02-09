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

package com.android.filesapp.shared.files

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.files.ui.FormattedLastModified
import com.android.filesapp.shared.files.ui.FormattedSize
import com.android.filesapp.shared.files.ui.FormattedType
import com.android.filesapp.shared.files.ui.Icon
import com.android.filesapp.shared.files.ui.IconTint
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ItemTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun file_composables_renderCorrectly() {
        val file =
            File(
                id = "1",
                displayName = "test.pdf",
                mimeType = "application/pdf",
                size = 1024 * 1024,
                lastModifiedMs = Instant.parse("2020-02-09T10:00:00Z").toEpochMilli(),
            )

        composeTestRule.setContent {
            val icon = file.Icon()
            val tint = file.IconTint()
            assertThat(icon).isEqualTo(Icons.Filled.InsertDriveFile)

            Text(file.FormattedType())
            Text(file.FormattedSize())
            Text(file.FormattedLastModified())
        }

        composeTestRule.onNodeWithText("pdf").assertExists()
        composeTestRule.onNodeWithText("1.0 MB").assertExists()
        composeTestRule.onNodeWithText("Feb 09, 2020").assertExists()
    }

    @Test
    fun directory_composables_renderCorrectly() {
        val directory =
            Directory(
                id = "2",
                displayName = "Documents",
                lastModifiedMs = Instant.parse("2020-02-09T10:00:00Z").toEpochMilli(),
            )

        composeTestRule.setContent {
            val icon = directory.Icon()
            val tint = directory.IconTint()
            assertThat(icon).isEqualTo(Icons.Filled.Folder)

            Text(directory.FormattedType())
            Text(directory.FormattedSize())
            Text(directory.FormattedLastModified())
        }

        composeTestRule
            .onNodeWithText(context.getString(com.android.filesapp.R.string.folder_type))
            .assertExists()
        composeTestRule
            .onNodeWithText(context.getString(com.android.filesapp.R.string.empty_size))
            .assertExists()
        composeTestRule.onNodeWithText("Feb 09, 2020").assertExists()
    }

    @Test
    fun lastModified_today_usesTimeFormat() {
        val now = System.currentTimeMillis()
        val item = Directory(id = "1", displayName = "Today", lastModifiedMs = now)

        composeTestRule.setContent { Text(item.FormattedLastModified()) }

        val expectedTime =
            LocalDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault())
                .format(
                    DateTimeFormatter.ofPattern(
                        context.getString(com.android.filesapp.R.string.last_modified_time)
                    )
                )

        composeTestRule.onNodeWithText(expectedTime).assertExists()
    }

    @Test
    fun lastModified_notToday_usesDateFormat() {
        val longAgo = Instant.parse("2020-01-01T00:00:00Z").toEpochMilli()
        val item = Directory(id = "1", displayName = "Old", lastModifiedMs = longAgo)

        composeTestRule.setContent { Text(item.FormattedLastModified()) }

        composeTestRule.onNodeWithText("Jan 01, 2020").assertExists()
    }
}
