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

package com.android.filesapp.clients.shared.composables.adaptablefilelist.layout

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.core.shell.FilesTheme
import com.android.filesapp.clients.shared.composables.adaptablefilelist.column.ColumnLayout
import com.android.filesapp.clients.shared.composables.adaptablefilelist.compact.CompactLayout
import com.android.filesapp.shared.Item
import com.android.filesapp.tests.helpers.createTestFile
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class RememberResponsiveFileListLayoutTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun rememberResponsiveFileListLayout_whenDesktopTrue_returnsColumnLayout() {
        var layout: Layout? = null
        composeTestRule.setContent {
            FilesTheme(isDesktopOverride = true) {
                layout = rememberResponsiveFileListLayout(onActivate = {})
            }
        }

        assertThat(layout).isInstanceOf(ColumnLayout::class.java)
    }

    @Test
    fun rememberResponsiveFileListLayout_whenDesktopFalse_returnsCompactLayout() {
        var layout: Layout? = null
        composeTestRule.setContent {
            FilesTheme(isDesktopOverride = false) {
                layout = rememberResponsiveFileListLayout(onActivate = {})
            }
        }

        assertThat(layout).isInstanceOf(CompactLayout::class.java)
    }

    @Test
    fun rememberResponsiveFileListLayout_onActivate_invokesCallback() {
        val onActivate: (Item) -> Unit = mock()
        val testItem = createTestFile(id = "1", displayName = "file.txt")
        var layout: Layout? = null

        composeTestRule.setContent {
            FilesTheme(isDesktopOverride = true) {
                layout = rememberResponsiveFileListLayout(onActivate = onActivate)
            }
        }

        layout?.onActivate?.invoke(testItem)
        verify(onActivate).invoke(testItem)
    }
}
