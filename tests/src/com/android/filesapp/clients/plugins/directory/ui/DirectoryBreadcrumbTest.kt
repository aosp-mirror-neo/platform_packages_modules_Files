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
import com.android.filesapp.tests.HiltTestActivity
import com.android.filesapp.tests.extensions.onNodeWithStringResId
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
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class DirectoryBreadcrumbTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)
    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule(activityClass = HiltTestActivity::class.java)

    private val navigator = mock<Navigator>()
    private val localServiceConnector = mock<LocalServiceForActiveUserConnector>()
    private val session = Session()
    private val itemLauncher = mock<ItemLauncher>()

    // Bind a real ViewModel since we want to test the integration
    @BindValue lateinit var viewModel: DirectoryViewModel

    @Before
    fun setup() {
        val mockLocalService = mock<LocalServiceForActiveUser>()
        val homeDir =
            Directory(
                id = ItemId(DataSourceName("test"), "Home", 0),
                displayName = "Home",
                lastModifiedMs = null,
            )
        whenever(mockLocalService.resolve(any())).doReturn(flowOf(LoadingResponse.Success(homeDir)))

        whenever(navigator.primaryRoute)
            .doReturn(MutableStateFlow<Route?>(Route.Directory(homeDir.id)))
        whenever(localServiceConnector.service).doReturn(MutableStateFlow(mockLocalService))

        viewModel = DirectoryViewModel(navigator, localServiceConnector, session, itemLauncher)
        hiltRule.inject()
    }

    @Test
    fun breadcrumbItems_areDisplayed() = runTest {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalNavigator provides navigator) {
                DirectoryBreadcrumb(viewModel = viewModel)
            }
        }

        // Verify that the items are displayed.
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            try {
                composeTestRule.onNodeWithStringResId(R.string.home_root).assertExists()
                true
            } catch (e: AssertionError) {
                false
            }
        }
    }
}
