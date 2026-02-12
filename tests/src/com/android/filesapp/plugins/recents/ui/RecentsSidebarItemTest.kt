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

package com.android.filesapp.plugins.recents.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.shared.navigation.LocalNavigator
import com.android.filesapp.shared.navigation.Navigator
import com.android.filesapp.shared.navigation.Route
import com.android.filesapp.test.extensions.onNodeWithStringResId
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

@RunWith(AndroidJUnit4::class)
class RecentsSidebarItemTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val navigator = mock(Navigator::class.java)
    private val currentRouteFlow = MutableStateFlow<String?>(null)

    @Before
    fun setup() {
        `when`(navigator.currentRoute).thenReturn(currentRouteFlow)

        composeTestRule.setContent {
            CompositionLocalProvider(LocalNavigator provides navigator) { RecentsSidebarItem() }
        }
    }

    @Test
    fun recentsSidebarItem_rendersCorrectly() {
        composeTestRule.onNodeWithStringResId(R.string.recents_root).assertExists()
    }

    @Test
    fun recentsSidebarItem_navigates_whenClicked() {
        composeTestRule.onNodeWithStringResId(R.string.recents_root).performClick()
        composeTestRule.waitForIdle()

        verify(navigator).navigate(Route.RECENTS)
    }

    @Test
    fun recentsSidebarItem_isSelected_whenRouteIsRecents() {
        currentRouteFlow.value = Route.RECENTS.path
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithStringResId(R.string.recents_root).assertIsSelected()
    }
}
