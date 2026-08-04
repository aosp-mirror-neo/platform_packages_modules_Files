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

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.preview.PreviewViewModel
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionState
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.Openable
import com.android.filesapp.tests.extensions.onNodeWithContentDescriptionResId
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/** Instrumented tests for [DesktopPreviewScreen] and [DesktopPreviewTopAppBar]. */
@RunWith(AndroidJUnit4::class)
class DesktopPreviewScreenTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val selection = mock<Selection<Item>>()
    private val navigator = mock<Navigator>()
    private val selectionStateFlow = MutableStateFlow(SelectionState<Item>())
    private val activeRouteFlow = MutableStateFlow<Route?>(Route.OverlayRoute.Preview)

    @Before
    fun setup() {
        whenever(selection.state).thenReturn(selectionStateFlow)
        whenever(navigator.activeRoute).thenReturn(activeRouteFlow)
    }

    private fun createViewModel() = PreviewViewModel(selection = selection, navigator = navigator)

    private fun createTestItemId(id: String) = ItemId(DataSourceName("test_source"), id, 0)

    private fun createMockItem(id: String, openable: Openable? = null): File {
        val mockCapabilities =
            mock<ItemCapabilities>().apply { whenever(this.openable).thenReturn(openable) }
        return mock<File>().apply {
            whenever(this.id).thenReturn(createTestItemId(id))
            whenever(this.displayName).thenReturn(id)
            whenever(this.capabilities).thenReturn(mockCapabilities)
            whenever(this.mimeType).thenReturn(MimeType.File.Unknown)
        }
    }

    @Test
    fun desktopPreviewScreen_rendersActivePage() {
        val mockPfd = mock<ParcelFileDescriptor>()
        val mockOpenable = mock<Openable> { onBlocking { open() } doReturn Result.success(mockPfd) }
        val mockItem = createMockItem("desktop_file.png", mockOpenable)
        selectionStateFlow.value = SelectionState(items = setOf(mockItem))
        val viewModel = createViewModel()

        composeTestRule.setContent { DesktopPreviewScreen(viewModel = viewModel) }
        composeTestRule.onRoot().assertExists()
        composeTestRule.onNodeWithText("desktop_file.png").assertIsDisplayed()
    }

    @Test
    fun desktopPreviewScreen_navigatesUpOnClickingBack() {
        val mockPfd = mock<ParcelFileDescriptor>()
        val mockOpenable = mock<Openable> { onBlocking { open() } doReturn Result.success(mockPfd) }
        val mockItem = createMockItem("desktop_file.png", mockOpenable)
        selectionStateFlow.value = SelectionState(items = setOf(mockItem))
        val viewModel = createViewModel()

        composeTestRule.setContent { DesktopPreviewScreen(viewModel = viewModel) }

        composeTestRule.onNodeWithContentDescriptionResId(R.string.back).performClick()
        verify(navigator).navigateUp()
    }

    @Test
    fun desktopPreviewTopAppBar_rendersTitle_andInvokesCallbacks() {
        var navClicked = false
        var prevClicked = false
        var nextClicked = false
        var openInNewClicked = false
        var infoClicked = false

        composeTestRule.setContent {
            DesktopPreviewTopAppBar(
                title = "IMG_1234.jpg",
                onNavigationClick = { navClicked = true },
                onPreviousClick = { prevClicked = true },
                onNextClick = { nextClicked = true },
                isPreviousEnabled = true,
                isNextEnabled = true,
                onOpenInNewClick = { openInNewClicked = true },
                onInfoClick = { infoClicked = true },
            )
        }

        composeTestRule.onNodeWithText("IMG_1234.jpg").assertIsDisplayed()

        composeTestRule.onNodeWithContentDescriptionResId(R.string.back).performClick()
        assertTrue(navClicked)

        composeTestRule.onNodeWithContentDescriptionResId(R.string.preview_previous).performClick()
        assertTrue(prevClicked)

        composeTestRule.onNodeWithContentDescriptionResId(R.string.preview_next).performClick()
        assertTrue(nextClicked)

        composeTestRule
            .onNodeWithContentDescriptionResId(R.string.preview_open_in_new)
            .performClick()
        assertTrue(openInNewClicked)

        composeTestRule.onNodeWithContentDescriptionResId(R.string.preview_info).performClick()
        assertTrue(infoClicked)
    }
}
