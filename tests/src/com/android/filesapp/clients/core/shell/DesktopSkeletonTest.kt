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
import androidx.compose.runtime.Composable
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
import com.android.filesapp.clients.shared.plugin.PluginSpec
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import com.android.filesapp.clients.shared.ui.AdaptiveProperties
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import com.android.filesapp.tests.helpers.createSingleSlotRegistration
import dagger.Lazy
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@RunWith(AndroidJUnit4::class)
class DesktopSkeletonTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun pickerFooterIsShown_inPickerMode() {
        setupDesktopSkeleton(
            sessionType = SessionType.OpenDocument,
            slotRegistrations =
                listOf(
                    createSingleSlotRegistration(
                        SingleSlot.PickerFooterPrimaryAction,
                        "open_action",
                    ),
                    createSingleSlotRegistration(
                        SingleSlot.PickerFooterSecondaryAction,
                        "cancel_action",
                    ),
                ),
        )

        composeTestRule.onNodeWithText("Bottom Bar").assertExists()
        composeTestRule.onNodeWithText("open_action").assertExists()
        composeTestRule.onNodeWithText("cancel_action").assertExists()
    }

    @Test
    fun compactLayout_showsBreadcrumbsAndPickerFooter() {
        setupDesktopSkeleton(
            sessionType = SessionType.OpenDocument,
            windowSize = DpSize(400.dp, 800.dp),
            slotRegistrations =
                listOf(
                    createSingleSlotRegistration(
                        SingleSlot.PickerFooterPrimaryAction,
                        "open_action",
                    )
                ),
            bottomBar = { Text("Breadcrumbs") },
        )

        composeTestRule.onNodeWithText("Breadcrumbs").assertIsDisplayed()
        composeTestRule.onNodeWithText("open_action").assertIsDisplayed()
    }

    @Test
    fun pickerFooterIsHidden_inManagerMode() {
        setupDesktopSkeleton(
            sessionType = SessionType.Manager,
            slotRegistrations =
                listOf(
                    createSingleSlotRegistration(
                        SingleSlot.PickerFooterPrimaryAction,
                        "open_action",
                    )
                ),
        )

        composeTestRule.onNodeWithText("Bottom Bar").assertExists()
        composeTestRule.onNodeWithText("open_action").assertDoesNotExist()
    }

    @Test
    fun expandedLayout_showsRootsListAndContent() {
        setupDesktopSkeleton(
            sessionType = SessionType.Manager,
            windowSize = DpSize(1000.dp, 1000.dp),
            rootsList = { Text("Roots List Content") },
            content = { Text("Main Area Content") },
        )

        composeTestRule.onNodeWithText("Roots List Content").assertIsDisplayed()
        composeTestRule.onNodeWithText("Main Area Content").assertIsDisplayed()
    }

    private fun setupDesktopSkeleton(
        sessionType: SessionType,
        windowSize: DpSize = DpSize(1000.dp, 1000.dp),
        slotRegistrations: List<SlotRegistration> = emptyList(),
        rootsList: @Composable (onRootClicked: () -> Unit) -> Unit = {},
        content: @Composable () -> Unit = {},
        bottomBar: @Composable () -> Unit = { Text("Bottom Bar") },
    ) {
        val testPlugin =
            object : Plugin {
                override val id = "test_plugin"
                override val slotRegistrations = slotRegistrations
            }

        val session = Session()
        val runtimeConfig = RuntimeConfiguration(type = sessionType)
        val pluginManager =
            PluginManager(
                pluginSpecs =
                    setOf(
                        PluginSpec(
                            id = testPlugin.id,
                            isEnabled = { true },
                            lazyPlugin = Lazy { testPlugin },
                        )
                    ),
                session = session,
            )

        composeTestRule.setContent {
            val adaptiveProperties =
                AdaptiveProperties(
                    windowSizeClass = WindowSizeClass.calculateFromSize(windowSize),
                    isDesktop = true,
                )

            CompositionLocalProvider(
                LocalAdaptiveProperties provides adaptiveProperties,
                LocalRuntimeConfiguration provides runtimeConfig,
                LocalSlotRenderer provides pluginManager,
            ) {
                DesktopSkeleton(
                    rootsList = rootsList,
                    topBar = { _, _ -> },
                    bottomBar = bottomBar,
                    content = content,
                )
            }
        }
    }
}
