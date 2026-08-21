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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.directory.DirectoryViewModel
import com.android.filesapp.clients.shared.LocalServiceForActiveUser
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.launcher.ItemLauncher
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.ResolveTarget
import com.android.filesapp.tests.HiltTestActivity
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class DirectoryTopBarComponentsTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)
    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule(activityClass = HiltTestActivity::class.java)

    private val navigator = mock<Navigator>()
    private val localServiceConnector = mock<LocalServiceForActiveUserConnector>()
    private val mockLocalService = mock<LocalServiceForActiveUser>()
    private val session = Session()
    private val itemLauncher = mock<ItemLauncher>()

    @BindValue lateinit var viewModel: DirectoryViewModel

    private val primaryRouteFlow =
        MutableStateFlow<Route?>(Route.Directory(ItemId(DataSourceName("mock_fs"), "Home", 0)))

    @Before
    fun setup() {
        val rootId = ItemId(DataSourceName("mock_fs"), "Home", 0)
        val docId = ItemId(DataSourceName("mock_fs"), "Home/Documents", 0)

        whenever(navigator.primaryRoute).doReturn(primaryRouteFlow)
        whenever(localServiceConnector.service).doReturn(MutableStateFlow(mockLocalService))

        // Mock resolutions for titles
        whenever(mockLocalService.resolve(eq(ResolveTarget.ItemId(rootId))))
            .doReturn(flowOf(LoadingResponse.Success(Directory(rootId, "Home", null))))
        whenever(mockLocalService.resolve(eq(ResolveTarget.ItemId(docId))))
            .doReturn(flowOf(LoadingResponse.Success(Directory(docId, "Documents", null))))

        viewModel = DirectoryViewModel(navigator, localServiceConnector, session, itemLauncher)
        hiltRule.inject()
    }

    @Test
    fun directoryTitle_changesWhenRouteChanges() = runTest {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalNavigator provides navigator) {
                DirectoryTitle(viewModel = viewModel)
            }
        }

        // Verify initial state
        composeTestRule.waitUntil(timeoutMillis = WAIT_UNTIL_TIMEOUT_MS) {
            composeTestRule.onAllNodesWithText("Home").fetchSemanticsNodes().isNotEmpty()
        }

        // Update the route
        primaryRouteFlow.value =
            Route.Directory(ItemId(DataSourceName("mock_fs"), "Home/Documents", 0))

        // Verify title updates
        composeTestRule.waitUntil(timeoutMillis = WAIT_UNTIL_TIMEOUT_MS) {
            composeTestRule.onAllNodesWithText("Documents").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun directoryBackIcon_triggersNavigateUp() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalNavigator provides navigator) { DirectoryBackIcon() }
        }

        val backDescription = composeTestRule.activity.getString(R.string.back)
        composeTestRule.onNodeWithContentDescription(backDescription).performClick()

        verify(navigator).navigateUp()
    }

    companion object {
        private const val WAIT_UNTIL_TIMEOUT_MS = 5_000L
    }
}
