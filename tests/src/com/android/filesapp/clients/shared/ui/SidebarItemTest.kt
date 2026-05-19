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

package com.android.filesapp.clients.shared.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.SidebarItem
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
class SidebarItemTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val navigator = mock<Navigator>()
    private val primaryRouteFlow = MutableStateFlow<Route?>(null)

    private val testLabelRes = R.string.home_root
    private val testRoute = Route.Home
    private val testIcon = Icons.Default.Home

    @Before
    fun setup() {
        // We mock the primaryRoute flow to allow tests to simulate navigation state changes
        // and verify that the SidebarItem responds correctly (e.g., by becoming selected).
        // SidebarItem collects this flow to determine if its assigned route is currently active.
        whenever(navigator.primaryRoute).thenReturn(primaryRouteFlow)
    }

    @Test
    fun sidebarItem_resId_rendersCorrectly() {
        renderSidebarItem {
            SidebarItem(labelStringResId = testLabelRes, icon = testIcon, route = testRoute)
        }

        composeTestRule.onNodeWithStringResId(testLabelRes).assertExists()
    }

    @Test
    fun sidebarItem_text_rendersCorrectly() {
        val rawText = "Raw Text Label"
        renderSidebarItem { SidebarItem(labelText = rawText, icon = testIcon, route = testRoute) }

        composeTestRule.onNodeWithText(rawText).assertExists()
    }

    @Test
    fun sidebarItem_navigates_whenClicked() {
        renderSidebarItem {
            SidebarItem(labelStringResId = testLabelRes, icon = testIcon, route = testRoute)
        }

        composeTestRule.onNodeWithStringResId(testLabelRes).performClick()
        composeTestRule.waitForIdle()

        verify(navigator).navigate(eq(testRoute), any())
    }

    @Test
    fun sidebarItem_isSelected_whenRouteMatches() {
        renderSidebarItem {
            SidebarItem(labelStringResId = testLabelRes, icon = testIcon, route = testRoute)
        }

        primaryRouteFlow.value = testRoute
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithStringResId(testLabelRes).assertIsSelected()
    }

    /**
     * Helper function to render a [SidebarItem] within the necessary test harness.
     *
     * We must provide a mocked [Navigator] via [LocalNavigator] because [SidebarItem] depends on it
     * to determine its selection state and to perform navigation when clicked.
     */
    private fun renderSidebarItem(content: @Composable () -> Unit) {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalNavigator provides navigator) { content() }
        }
    }
}
