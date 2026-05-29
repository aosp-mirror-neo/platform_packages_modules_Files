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

package com.android.filesapp.clients.shared.composables

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.tests.HiltTestActivity
import com.android.filesapp.tests.extensions.onNodeWithStringResId
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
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
@HiltAndroidTest
class TabComponentsTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule(activityClass = HiltTestActivity::class.java)

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    fun tabButton_triggersNavigationOnClick() {
        val mockNavigator = mock<Navigator>()
        whenever(mockNavigator.primaryRoute).thenReturn(MutableStateFlow(Route.Home))
        composeTestRule.setContent {
            CompositionLocalProvider(LocalNavigator provides mockNavigator) {
                TabButton(labelResId = R.string.recents_root, route = Route.Recents)
            }
        }

        composeTestRule.onNodeWithStringResId(R.string.recents_root).performClick()

        verify(mockNavigator).navigate(eq(Route.Recents), any())
    }

    @Test
    fun tabPaneSwitcher_rendersContent() {
        composeTestRule.setContent {
            TabPaneSwitcher {
                TabButton(R.string.home_root, isSelected = false, onClick = {})
                TabButton(R.string.recents_root, isSelected = false, onClick = {})
            }
        }

        composeTestRule.onNodeWithStringResId(R.string.home_root).assertExists()
        composeTestRule.onNodeWithStringResId(R.string.recents_root).assertExists()
    }
}
