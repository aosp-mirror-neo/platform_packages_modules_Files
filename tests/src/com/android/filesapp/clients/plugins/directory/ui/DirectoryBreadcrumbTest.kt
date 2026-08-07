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
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.plugins.directory.DirectoryViewModel
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.services.local.fake.FakeLocalService
import com.android.filesapp.services.local.fake.InMemoryDocumentsProvider
import com.android.filesapp.services.local.fake.InMemoryFileSystem
import com.android.filesapp.services.local.fake.StaticDirectoryConfig
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.ItemId
import com.android.filesapp.tests.HiltTestActivity
import com.android.filesapp.tests.helpers.asUserContext
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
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

    // Bind a real ViewModel since we want to test the integration
    @BindValue lateinit var viewModel: DirectoryViewModel

    @Before
    fun setup() {
        val fileSystem = InMemoryFileSystem(listOf(StaticDirectoryConfig("Home", emptyList())))
        val docsProvider = InMemoryDocumentsProvider(emptyList())
        val fakeLocalService = FakeLocalService(fileSystem, docsProvider, simulatedLatencyMs = 0L)

        whenever(navigator.primaryRoute)
            .doReturn(
                MutableStateFlow<Route?>(
                    Route.Directory(ItemId(DataSourceName("in_memory_fs"), "Home", 0))
                )
            )
        whenever(localServiceConnector.service)
            .doReturn(MutableStateFlow(fakeLocalService.asUserContext()))

        viewModel = DirectoryViewModel(navigator, localServiceConnector)
        hiltRule.inject()
    }

    @Test
    fun breadcrumbItems_areDisplayed() = runTest {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalNavigator provides navigator) {
                DirectoryBreadcrumb(viewModel = viewModel)
            }
        }

        // Verify that the items are displayed
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            try {
                composeTestRule.onNodeWithText("Home").assertExists()
                true
            } catch (e: AssertionError) {
                false
            }
        }
    }
}
