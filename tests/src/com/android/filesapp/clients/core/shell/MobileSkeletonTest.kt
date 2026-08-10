/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.filesapp.clients.core.shell

import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.core.PluginManager
import com.android.filesapp.clients.shared.configuration.LocalRuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.plugin.LocalSlotRenderer
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionState
import com.android.filesapp.clients.shared.ui.AdaptiveProperties
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import com.android.filesapp.shared.Item
import com.android.filesapp.tests.helpers.createSingleSlotRegistration
import com.android.filesapp.tests.helpers.toSpec
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@RunWith(AndroidJUnit4::class)
class MobileSkeletonTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun compactLayout_showsTopBarAndContent() {
        setupMobileSkeleton(windowSize = DpSize(400.dp, 800.dp))

        composeTestRule.onNodeWithText("Top Bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Content").assertIsDisplayed()
        // In compact size, Roots List and Bottom Bar are not rendered.
        composeTestRule.onNodeWithText("Bottom Bar").assertDoesNotExist()
        composeTestRule.onNodeWithText("Roots List").assertDoesNotExist()
    }

    @Test
    fun expandedLayout_showsAllComponents() {
        setupMobileSkeleton(windowSize = DpSize(1000.dp, 800.dp))

        composeTestRule.onNodeWithText("Top Bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Content").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bottom Bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Roots List").assertIsDisplayed()
    }

    @Test
    fun floatingSelectionBar_showsWhenItemSelected() {
        val fakeItem = mock<Item>()
        val selectionState = SelectionState<Item>(items = setOf(fakeItem))

        setupMobileSkeleton(
            windowSize = DpSize(400.dp, 800.dp),
            initialSelectionState = selectionState,
            slotRegistrations =
                listOf(
                    createSingleSlotRegistration(
                        SingleSlot.PrimarySelectionBarAction,
                        "primary_action",
                    )
                ),
        )

        composeTestRule.onNodeWithText("primary_action").assertIsDisplayed()
    }

    private fun setupMobileSkeleton(
        windowSize: DpSize = DpSize(400.dp, 800.dp),
        initialSelectionState: SelectionState<Item> = SelectionState(),
        slotRegistrations: List<SlotRegistration> = emptyList(),
    ) {
        val testPlugin =
            object : Plugin {
                override val id = "test_plugin"
                override val slotRegistrations = slotRegistrations
            }

        val session = Session()
        val runtimeConfig = RuntimeConfiguration(type = SessionType.Manager)
        val pluginManager =
            PluginManager(pluginSpecs = setOf(testPlugin.toSpec()), session = session)

        composeTestRule.setContent {
            val adaptiveProperties =
                AdaptiveProperties(
                    windowSizeClass = WindowSizeClass.calculateFromSize(windowSize),
                    isDesktop = false,
                )

            val selection =
                mock<Selection<Item>> {
                    on { state } doReturn MutableStateFlow(initialSelectionState)
                }

            CompositionLocalProvider(
                LocalAdaptiveProperties provides adaptiveProperties,
                LocalRuntimeConfiguration provides runtimeConfig,
                LocalSlotRenderer provides pluginManager,
                LocalSelection provides selection,
            ) {
                MobileSkeleton(
                    rootsList = { Text("Roots List") },
                    topBar = { _, _ -> Text("Top Bar") },
                    bottomBar = { Text("Bottom Bar") },
                    content = { Text("Content") },
                )
            }
        }
    }
}
