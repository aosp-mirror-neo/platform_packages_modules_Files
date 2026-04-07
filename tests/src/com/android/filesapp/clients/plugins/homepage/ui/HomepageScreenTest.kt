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

package com.android.filesapp.clients.plugins.homepage.ui

import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.plugin.LocalSlotRenderer
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRenderer
import com.android.filesapp.clients.shared.ui.LocalWindowSizeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@RunWith(AndroidJUnit4::class)
class HomepageScreenTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val twoColumnRenderer =
        object : SlotRenderer {
            @Composable
            override fun contentForSlot(slot: SingleSlot, maxItems: Int, currentRoute: Route?) {
                when (slot) {
                    SingleSlot.HOMEPAGE_WIDE_COLUMN_SLOT -> {
                        Text("Wide Column Item")
                    }
                    else -> {}
                }
            }

            @Composable
            override fun generateContentForSlot(
                slot: MultiSlot,
                maxItems: Int,
                currentRoute: Route?,
            ): List<PluginContent> {
                return when (slot) {
                    MultiSlot.HOMEPAGE_HORIZONTAL_SLOT ->
                        listOf(
                            PluginContent(
                                id = "horizontal_1",
                                priority = Order.FIRST,
                                content = { Text("Horizontal Item 1") },
                            ),
                            PluginContent(
                                id = "horizontal_2",
                                priority = Order.FIRST,
                                content = { Text("Horizontal Item 2") },
                            ),
                        )
                    MultiSlot.HOMEPAGE_NARROW_COLUMN_SLOT ->
                        listOf(
                            PluginContent(
                                id = "column_1",
                                priority = Order.FIRST,
                                content = { Text("Narrow Column Item 1") },
                            ),
                            PluginContent(
                                id = "column_2",
                                priority = Order.FIRST,
                                content = { Text("Narrow Column Item 2") },
                            ),
                        )
                    else -> emptyList()
                }
            }
        }

    private val oneColumnRenderer =
        object : SlotRenderer {
            @Composable
            override fun contentForSlot(slot: SingleSlot, maxItems: Int, currentRoute: Route?) {
                if (slot == SingleSlot.HOMEPAGE_WIDE_COLUMN_SLOT) {
                    Text("Wide Column Item")
                }
            }

            @Composable
            override fun generateContentForSlot(
                slot: MultiSlot,
                maxItems: Int,
                currentRoute: Route?,
            ): List<PluginContent> {
                return if (slot == MultiSlot.HOMEPAGE_NARROW_COLUMN_SLOT) {
                    listOf(
                        PluginContent(
                            id = "column_1",
                            priority = Order.FIRST,
                            content = { Text("Narrow Column Item 1") },
                        )
                    )
                } else {
                    emptyList()
                }
            }
        }

    @Test
    fun homepage_displaysContent_twoNarrowColumns_whenLargeScreen() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalSlotRenderer provides twoColumnRenderer,
                LocalWindowSizeClass provides
                    WindowSizeClass.calculateFromSize(DpSize(900.dp, 800.dp)),
            ) {
                HomepageScreen()
            }
        }

        composeTestRule.onNodeWithText("Horizontal Item 1").assertExists()
        composeTestRule.onNodeWithText("Horizontal Item 2").assertExists()
        composeTestRule.onNodeWithText("Narrow Column Item 1").assertExists()
        composeTestRule.onNodeWithText("Narrow Column Item 2").assertExists()
        composeTestRule.onNodeWithText("Wide Column Item").assertDoesNotExist()
    }

    @Test
    fun homepage_displaysContent_twoNarrowColumns_whenCompactScreen() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalSlotRenderer provides twoColumnRenderer,
                LocalWindowSizeClass provides
                    WindowSizeClass.calculateFromSize(DpSize(400.dp, 800.dp)),
            ) {
                HomepageScreen()
            }
        }

        composeTestRule.onNodeWithText("Horizontal Item 1").assertExists()
        composeTestRule.onNodeWithText("Horizontal Item 2").assertExists()
        composeTestRule.onNodeWithText("Narrow Column Item 1").assertExists()
        composeTestRule.onNodeWithText("Narrow Column Item 2").assertExists()
        composeTestRule.onNodeWithText("Wide Column Item").assertDoesNotExist()
    }

    @Test
    fun homepage_displaysContent_singleNarrowColumn_whenLargeScreen() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalSlotRenderer provides oneColumnRenderer,
                LocalWindowSizeClass provides
                    WindowSizeClass.calculateFromSize(DpSize(900.dp, 800.dp)),
            ) {
                HomepageScreen()
            }
        }

        composeTestRule.onNodeWithText("Wide Column Item").assertExists()
        composeTestRule.onNodeWithText("Narrow Column Item 1").assertDoesNotExist()
    }

    @Test
    fun homepage_displaysContent_singleNarrowColumn_whenCompactScreen() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalSlotRenderer provides oneColumnRenderer,
                LocalWindowSizeClass provides
                    WindowSizeClass.calculateFromSize(DpSize(400.dp, 800.dp)),
            ) {
                HomepageScreen()
            }
        }

        composeTestRule.onNodeWithText("Narrow Column Item 1").assertExists()
        composeTestRule.onNodeWithText("Wide Column Item").assertDoesNotExist()
    }
}
