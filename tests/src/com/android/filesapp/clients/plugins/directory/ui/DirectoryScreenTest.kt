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

package com.android.filesapp.clients.plugins.directory.ui

import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.testing.asPagingSourceFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.directory.DirectoryViewModel
import com.android.filesapp.clients.shared.LocalServiceForActiveUser
import com.android.filesapp.clients.shared.composables.fileview.ROW_DISABLED_ALPHA
import com.android.filesapp.clients.shared.configuration.LocalRuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.launcher.ItemLauncher
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionState
import com.android.filesapp.clients.shared.ui.AdaptiveProperties
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import com.android.filesapp.clients.shared.ui.LocalClock
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.ViewMode
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.Queryable
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.PagedQueryResult
import com.android.filesapp.tests.HiltTestActivity
import com.android.filesapp.tests.extensions.assertItemOpacity
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class DirectoryScreenTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule(activityClass = HiltTestActivity::class.java)

    private val navigator = mock<Navigator>()
    private val localServiceConnector = mock<LocalServiceForActiveUserConnector>()
    private val selection = mock<Selection<Item>>()
    private val systemClock = Clock.systemDefaultZone()
    private val session = Session()
    private val itemLauncher = mock<ItemLauncher>()

    // Bind a real ViewModel since we want to test the integration
    @BindValue lateinit var viewModel: DirectoryViewModel

    @Before
    fun setup() {
        val mockLocalService = mock<LocalServiceForActiveUser>()
        val mockQueryable = mock<Queryable>()
        val dataSource = DataSourceName("test")

        val childItems =
            listOf(
                Directory(ItemId(dataSource, "Documents", 0), "Documents", null),
                Directory(ItemId(dataSource, "Pictures", 0), "Pictures", null),
                Directory(ItemId(dataSource, "Music", 0), "Music", null),
                File(
                    ItemId(dataSource, "vacation.jpg", 0),
                    "vacation.jpg",
                    null,
                    mimeType = MimeType.File.Type("image", "jpeg"),
                    size = 1024 * 500,
                ),
                File(
                    ItemId(dataSource, "profile.png", 0),
                    "profile.png",
                    null,
                    mimeType = MimeType.File.Type("image", "png"),
                    size = 1024 * 500,
                ),
            )

        val homeDir =
            Directory(
                id = ItemId(dataSource, "Home", 0),
                displayName = "Home",
                lastModifiedMs = null,
                capabilities = ItemCapabilities.with(queryable = mockQueryable),
            )

        runBlocking {
            whenever(mockQueryable.children(any(), any()))
                .doReturn(
                    PagedQueryResult(
                        Pager(
                                config = PagingConfig(pageSize = 20),
                                pagingSourceFactory = childItems.asPagingSourceFactory(),
                            )
                            .flow
                    )
                )
        }

        whenever(mockLocalService.resolve(any())).doReturn(flowOf(LoadingResponse.Success(homeDir)))

        val mockSelectionState = MutableStateFlow(SelectionState<Item>())
        whenever(selection.state).thenReturn(mockSelectionState)
        whenever(navigator.primaryRoute)
            .doReturn(MutableStateFlow<Route?>(Route.Directory(homeDir.id)))
        whenever(localServiceConnector.service).doReturn(MutableStateFlow(mockLocalService))
        whenever(selection.isSelected(any())).thenReturn(false)

        viewModel = DirectoryViewModel(navigator, localServiceConnector, session, itemLauncher)
        hiltRule.inject()
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    private fun setDirectoryContent(size: DpSize, isDesktop: Boolean = false) {
        composeTestRule.setContent {
            val windowSizeClass = WindowSizeClass.calculateFromSize(size)
            CompositionLocalProvider(
                LocalAdaptiveProperties provides
                    AdaptiveProperties(windowSizeClass, isDesktop = isDesktop),
                LocalNavigator provides navigator,
                LocalSelection provides selection,
                LocalClock provides systemClock,
                LocalRuntimeConfiguration provides session.state,
            ) {
                DirectoryScreen()
            }
        }
    }

    @Test
    fun directoryScreen_rendersItemsFromViewModel() {
        setDirectoryContent(DpSize(400.dp, 800.dp))

        // Items from DirectoryViewModel: Documents, Pictures, Music, vacation.jpg, profile.png
        composeTestRule.onNodeWithText("Documents").assertExists()
        composeTestRule.onNodeWithText("Pictures").assertExists()
        composeTestRule.onNodeWithText("Music").assertExists()
        composeTestRule.onNodeWithText("vacation.jpg").assertExists()
        composeTestRule.onNodeWithText("profile.png").assertExists()
    }

    @Test
    fun directoryScreen_compactWidth_usesCompactLayout() {
        setDirectoryContent(DpSize(400.dp, 800.dp))

        // In CompactLayout, the column header (e.g., "Name") should NOT exist.
        composeTestRule.onNodeWithStringResId(R.string.column_name).assertDoesNotExist()
        composeTestRule.onNodeWithText("vacation.jpg").assertExists()
    }

    @Test
    fun directoryScreen_isDesktop_usesColumnLayout() {
        setDirectoryContent(DpSize(900.dp, 800.dp), isDesktop = true)

        // In ColumnLayout, the column header "Name" SHOULD exist.
        composeTestRule.onNodeWithStringResId(R.string.column_name).assertExists()
        composeTestRule.onNodeWithText("vacation.jpg").assertExists()
    }

    @Test
    fun directoryScreen_viewModeGrid_usesGridLayout() {
        setDirectoryContent(DpSize(900.dp, 800.dp), isDesktop = true)

        viewModel.updateViewMode(ViewMode.Grid)

        // In GridLayout, the column header "Name" should NOT exist, even on expanded screens.
        composeTestRule.onNodeWithStringResId(R.string.column_name).assertDoesNotExist()
        composeTestRule.onNodeWithText("vacation.jpg").assertExists()
    }

    @Test
    fun directoryScreen_withMimeTypeFilter_disablesNonMatchingFilesAndEnablesContainers() {
        session.initialize(
            RuntimeConfiguration(type = SessionType.OpenDocument, mimeTypes = setOf("image/png"))
        )
        setDirectoryContent(DpSize(400.dp, 800.dp))

        // Containers remain enabled
        composeTestRule.onNodeWithText("Documents").assertItemOpacity(1f)
        composeTestRule.onNodeWithText("Pictures").assertItemOpacity(1f)
        composeTestRule.onNodeWithText("Music").assertItemOpacity(1f)

        // Matching file is enabled
        composeTestRule.onNodeWithText("profile.png").assertItemOpacity(1f)

        // Non-matching file is disabled
        composeTestRule.onNodeWithText("vacation.jpg").assertItemOpacity(ROW_DISABLED_ALPHA)
    }

    @Test
    fun directoryScreen_emptyDirectory_rendersEmptyState() {
        val mockLocalService = mock<LocalServiceForActiveUser>()
        val mockQueryable = mock<Queryable>()
        val dataSource = DataSourceName("test")
        val emptyDir =
            Directory(
                id = ItemId(dataSource, "EmptyFolder", 0),
                displayName = "EmptyFolder",
                lastModifiedMs = null,
                capabilities = ItemCapabilities.with(queryable = mockQueryable),
            )

        runBlocking {
            whenever(mockQueryable.children(any(), any()))
                .doReturn(
                    PagedQueryResult(
                        Pager(
                                config = PagingConfig(pageSize = 20),
                                pagingSourceFactory = emptyList<Item>().asPagingSourceFactory(),
                            )
                            .flow
                    )
                )
        }

        whenever(mockLocalService.resolve(any()))
            .doReturn(flowOf(LoadingResponse.Success(emptyDir)))
        whenever(navigator.primaryRoute)
            .doReturn(MutableStateFlow<Route?>(Route.Directory(emptyDir.id)))
        whenever(localServiceConnector.service).doReturn(MutableStateFlow(mockLocalService))

        viewModel = DirectoryViewModel(navigator, localServiceConnector, session, itemLauncher)

        setDirectoryContent(DpSize(400.dp, 800.dp))

        composeTestRule.onNodeWithStringResId(R.string.no_items).assertExists()
    }

    @Test
    fun directoryScreen_isDesktop_showsBreadcrumb() {
        setDirectoryContent(DpSize(900.dp, 800.dp), isDesktop = true)

        // Breadcrumb composable has a test tag on it.
        composeTestRule.onNodeWithTag("Breadcrumb").assertExists()
    }

    @Test
    fun directoryScreen_notDesktop_hidesBreadcrumb() {
        setDirectoryContent(DpSize(900.dp, 800.dp), isDesktop = false)

        // Breadcrumb composable has a test tag on it.
        composeTestRule.onNodeWithTag("Breadcrumb").assertDoesNotExist()
    }
}
