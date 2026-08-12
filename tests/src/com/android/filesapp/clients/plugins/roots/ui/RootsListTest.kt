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

package com.android.filesapp.clients.plugins.roots.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.plugins.roots.RootsViewModel
import com.android.filesapp.clients.shared.LocalServiceForActiveUser
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.tests.HiltTestActivity
import com.android.filesapp.tests.helpers.createTestRoot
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
class RootsListTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)
    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule(activityClass = HiltTestActivity::class.java)

    private val navigator = mock<Navigator>()
    private val localServiceConnector = mock<LocalServiceForActiveUserConnector>()
    private val localService = mock<LocalServiceForActiveUser>()
    private val rootsFlow = MutableStateFlow<LoadingResponse<List<Root>>>(LoadingResponse.Loading())

    @BindValue lateinit var viewModel: RootsViewModel

    @Before
    fun setup() {
        whenever(navigator.primaryRoute).doReturn(MutableStateFlow(null))
        whenever(localServiceConnector.service).doReturn(MutableStateFlow(localService))
        whenever(localService.observeRoots()).doReturn(rootsFlow)

        viewModel = RootsViewModel(localServiceConnector, navigator, Session())
        hiltRule.inject()
    }

    @Test
    fun rootsList_displaysRoots() = runTest {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalNavigator provides navigator) {
                RootsList(viewModel = viewModel)
            }
        }

        // Initially nothing shown (loading)
        composeTestRule.onNodeWithText("My Device").assertDoesNotExist()

        // Provide roots
        rootsFlow.value = LoadingResponse.Success(listOf(createTestRoot(displayName = "My Device")))

        // Assert text is displayed
        composeTestRule.onNodeWithText("My Device").assertExists()
    }
}
