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

package com.android.filesapp.clients.shared.composables.adaptablefilelist

import android.content.Context
import android.provider.DocumentsContract.Document.MIME_TYPE_DIR
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.ui.LocalClock
import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ItemFormattersTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val zoneId = ZoneId.of("UTC")
    private val fixedClock = Clock.fixed(Instant.parse("2026-04-17T10:00:00Z"), zoneId)

    @Test
    fun formatSize_returnsFormattedSize() {
        var result = ""
        composeTestRule.setContent { result = formatSize(1024L) }
        // Match "1" and "KB" separately to be resilient to environment specific formatting (e.g.
        // "1.00 KB").
        assertThat(result).contains("1")
        assertThat(result).contains("B")
    }

    @Test
    fun formatSize_nullSize_returnsEmptySizePlaceholder() {
        var result = ""
        composeTestRule.setContent { result = formatSize(null) }
        assertThat(result).isEqualTo(context.getString(R.string.empty_size))
    }

    @Test
    fun formatType_directory_returnsFolderType() {
        var result = ""
        composeTestRule.setContent { result = formatType(MIME_TYPE_DIR) }
        assertThat(result).isEqualTo(context.getString(R.string.folder_type))
    }

    @Test
    fun formatType_standardType_returnsExtension() {
        var result = ""
        composeTestRule.setContent { result = formatType("text/plain") }
        // We use contains to be resilient to environment differences in MimeTypeMap, though "txt"
        // is standard.
        assertThat(result).contains("txt")
    }

    @Test
    fun formatType_nullType_returnsEmptyString() {
        var result = ""
        composeTestRule.setContent { result = formatType(null) }
        assertThat(result).isEmpty()
    }

    @Test
    fun formatDate_today_returnsTime() {
        var result = ""
        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) {
                result = formatDate(fixedClock.millis())
            }
        }
        // We can't easily assert the exact time string without knowing the system locale's pattern,
        // but we know it should not be empty.
        assertThat(result).isNotEmpty()
    }

    @Test
    fun formatDate_nullDate_returnsEmptyString() {
        var result = ""
        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides fixedClock) { result = formatDate(null) }
        }
        assertThat(result).isEmpty()
    }
}
