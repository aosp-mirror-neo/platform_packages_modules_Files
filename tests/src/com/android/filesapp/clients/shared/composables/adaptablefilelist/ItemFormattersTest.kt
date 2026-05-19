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
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.MimeType
import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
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
        setContentWithLocale { result = formatSize(1024L) }
        assertThat(result).isEqualTo("1.0 kB")
    }

    @Test
    fun formatSize_nullSize_returnsEmptySizePlaceholder() {
        var result = ""
        setContentWithLocale { result = formatSize(null) }
        assertThat(result).isEqualTo(context.getString(R.string.empty_size))
    }

    @Test
    fun formatType_directory_returnsFolderType() {
        var result = ""
        setContentWithLocale { result = formatType(MimeType.Dir) }
        assertThat(result).isEqualTo(context.getString(R.string.folder_type))
    }

    @Test
    fun formatType_standardType_returnsExtension() {
        var result = ""
        setContentWithLocale { result = formatType(MimeType.File.Type("text", "plain")) }
        assertThat(result).isEqualTo("txt")
    }

    @Test
    fun formatType_nullType_returnsEmptyString() {
        var result = ""
        setContentWithLocale { result = formatType(MimeType.File.Unknown) }
        assertThat(result).isEmpty()
    }

    @Test
    fun formatDate_today_returnsTime() {
        var result = ""
        setContentWithLocale { result = formatDate(fixedClock.millis()) }
        assertThat(result).isEqualTo("10:00 AM")
    }

    @Test
    fun formatDate_nullDate_returnsEmptyString() {
        var result = ""
        setContentWithLocale { result = formatDate(null) }
        assertThat(result).isEmpty()
    }

    private fun setContentWithLocale(
        locale: Locale = Locale.US,
        clock: Clock = fixedClock,
        content: @Composable () -> Unit,
    ) {
        val configuration =
            Configuration(context.resources.configuration).apply { setLocale(locale) }
        val localizedContext = context.createConfigurationContext(configuration)
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalConfiguration provides configuration,
                LocalContext provides localizedContext,
                LocalClock provides clock,
                content = content,
            )
        }
    }
}
