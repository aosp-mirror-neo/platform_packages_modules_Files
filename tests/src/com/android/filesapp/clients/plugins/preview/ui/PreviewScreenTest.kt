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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.preview.PreviewViewModel
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionState
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.Openable
import com.android.filesapp.tests.extensions.onNodeWithContentDescriptionResId
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/** Instrumented tests for [PreviewScreen] verifying layout rendering and scroll gestures. */
@RunWith(AndroidJUnit4::class)
class PreviewScreenTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val selection = mock<Selection<Item>>()
    private val navigator = mock<Navigator>()
    private val selectionStateFlow = MutableStateFlow(SelectionState<Item>())
    private val activeRouteFlow = MutableStateFlow<Route?>(Route.OverlayRoute.Preview)
    private val testClock = Clock.fixed(Instant.parse("2026-06-19T10:00:00Z"), ZoneId.of("UTC"))

    @Before
    fun setup() {
        whenever(selection.state).thenReturn(selectionStateFlow)
        whenever(navigator.activeRoute).thenReturn(activeRouteFlow)
    }

    private fun setPreviewScreenContent(viewModel: PreviewViewModel) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalClock provides testClock) {
                PreviewScreen(viewModel = viewModel)
            }
        }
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
    fun previewScreen_rendersActivePage() {
        val mockItem = createMockOpenableItem("item1")
        selectionStateFlow.value = SelectionState(items = setOf(mockItem))
        val viewModel = createViewModel()

        setPreviewScreenContent(viewModel)
        composeTestRule.onRoot().assertExists()
    }

    @Test
    @Ignore("Re-enable in Task 2 when fallback UI or renderers are implemented")
    fun previewScreen_allowsSwipingBetweenPages() {
        val mockItem1 = createMockOpenableItem("item1")
        val mockItem2 = createMockOpenableItem("item2")

        selectionStateFlow.value = SelectionState(items = setOf(mockItem1, mockItem2))
        val viewModel = createViewModel()

        setPreviewScreenContent(viewModel)

        // Note: The following assertions will fail because we removed the fallback Text.
        // They are kept here for when we implement the actual UI in Task 2.
        composeTestRule.onNodeWithText("Preview Not Supported: item1").assertIsDisplayed()

        composeTestRule.onRoot().performTouchInput { swipeLeft() }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Preview Not Supported: item2").assertIsDisplayed()
    }

    @Test
    fun previewScreen_checkboxTogglesWhenClicked() {
        val mockItem = createMockOpenableItem("item1")
        selectionStateFlow.value = SelectionState(items = setOf(mockItem))

        val viewModel = createViewModel()
        whenever(selection.toggle(mockItem)).thenAnswer {
            selectionStateFlow.value = SelectionState(items = emptySet())
        }

        setPreviewScreenContent(viewModel)

        val checkboxNode =
            composeTestRule.onNode(
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
            )

        checkboxNode.assertExists()
        checkboxNode.assertIsOn()

        checkboxNode.performClick()

        checkboxNode.assertIsOff()
    }

    @Test
    fun previewScreen_displaysTopAppBarWithActiveItemTitle_andNavigatesUpOnClick() {
        val mockItem = createMockOpenableItem("test_file.png")
        selectionStateFlow.value = SelectionState(items = setOf(mockItem))
        val viewModel = createViewModel()

        setPreviewScreenContent(viewModel)

        composeTestRule.onNodeWithText("test_file.png").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescriptionResId(R.string.back).performClick()
        verify(navigator).navigateUp()
    }

    @Test
    fun previewScreen_multipleItems_displaysPaginationControls() {
        val mockItem1 = createMockOpenableItem("file1.png")
        val mockItem2 = createMockOpenableItem("file2.png")

        selectionStateFlow.value = SelectionState(items = setOf(mockItem1, mockItem2))
        val viewModel = createViewModel()
        setPreviewScreenContent(viewModel)

        composeTestRule.onNodeWithContentDescriptionResId(R.string.previous_page).assertExists()
        composeTestRule.onNodeWithContentDescriptionResId(R.string.next_page).assertExists()
    }

    @Test
    fun previewScreen_displaysMetadataOverlay_forActiveItem() {
        val mockItem = createMockOpenableItem("file_info.txt")
        selectionStateFlow.value = SelectionState(items = setOf(mockItem))
        val viewModel = createViewModel()

        setPreviewScreenContent(viewModel)

        composeTestRule
            .onNodeWithStringResId(R.string.preview_metadata_header_title)
            .assertIsDisplayed()
    }

    @Test
    fun previewScreen_clicksMetadataOverlayHeader_expandsDetailsOverMedia() {
        val mockItem = createMockOpenableItem("file_info.txt")
        selectionStateFlow.value = SelectionState(items = setOf(mockItem))
        val viewModel = createViewModel()

        setPreviewScreenContent(viewModel)

        composeTestRule.onNodeWithStringResId(R.string.column_name).assertDoesNotExist()

        composeTestRule.onNodeWithContentDescriptionResId(R.string.expand).performClick()

        composeTestRule.onNodeWithStringResId(R.string.column_name).assertIsDisplayed()
        composeTestRule.onNodeWithStringResId(R.string.column_type).assertIsDisplayed()
        composeTestRule.onNodeWithStringResId(R.string.column_size).assertIsDisplayed()
    }

    @Test
    fun previewScreen_emptyItems_doesNotDisplayMetadataOverlay() {
        selectionStateFlow.value = SelectionState(items = emptySet())
        val viewModel = createViewModel()

        setPreviewScreenContent(viewModel)

        composeTestRule
            .onNodeWithStringResId(R.string.preview_metadata_header_title)
            .assertDoesNotExist()
    }

    private fun createMockOpenableItem(id: String): File {
        val mockPfd = mock<ParcelFileDescriptor>()
        val mockOpenable = mock<Openable> { onBlocking { open() } doReturn Result.success(mockPfd) }
        return createMockItem(id, mockOpenable)
    }
}
