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
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.shared.navigation.LocalNavController
import com.android.filesapp.shared.navigation.Route
import com.android.filesapp.test.extensions.onNodeWithStringResId
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecentsSidebarItemTest {

    @get:Rule val composeTestRule = createComposeRule()

    private lateinit var navController: NavHostController

    @Before
    fun setup() {
        composeTestRule.setContent {
            navController = rememberNavController()
            NavHost(navController, startDestination = "default") {
                composable("default") {}
                composable(Route.RECENTS.path) {}
            }

            CompositionLocalProvider(LocalNavController provides navController) {
                RecentsSidebarItem()
            }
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

        assertEquals(Route.RECENTS.path, navController.currentDestination?.route)
    }

    @Test
    fun recentsSidebarItem_doesNotAddDuplicateToBackstack_whenClickedMultipleTimes() {
        // Click once to navigate to Recents route ("default" is the start route).
        composeTestRule.onNodeWithStringResId(R.string.recents_root).performClick()
        composeTestRule.waitForIdle()

        // Recents should be selected when the route has been navigated to.
        composeTestRule.onNodeWithStringResId(R.string.recents_root).assertIsSelected()

        // Record backstack size after one navigation to Recents
        // Backstack should be ["dummy", Route.RECENTS]
        val initialSize = navController.currentBackStack.value.size

        // Click on Recents again
        composeTestRule.onNodeWithStringResId(R.string.recents_root).performClick()
        composeTestRule.waitForIdle()

        // The backstack size should remain the same (i.e. multiple clicks shoudln't add new entries
        // to the backstack).
        assertEquals(initialSize, navController.currentBackStack.value.size)
    }
}
