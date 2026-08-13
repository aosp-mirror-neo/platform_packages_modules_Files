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

package com.android.filesapp.clients.core.shell

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.core.PluginManager
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.plugin.LocalSlotRenderer
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.PluginSpec
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import dagger.Lazy
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DesktopPickerFooterTest {

    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun actionsAreDisplayed() {
        val testPlugin =
            object : Plugin {
                override val id = "test_plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PickerFooterPrimaryAction,
                            content = {
                                PluginContent(
                                    id = "test_primary",
                                    priority = Order.FIRST,
                                    content = {
                                        Text("Open", modifier = Modifier.testTag("Primary"))
                                    },
                                )
                            },
                        ),
                        SlotRegistration(
                            type = SingleSlot.PickerFooterSecondaryAction,
                            content = {
                                PluginContent(
                                    id = "test_secondary",
                                    priority = Order.FIRST,
                                    content = {
                                        Text("Cancel", modifier = Modifier.testTag("Secondary"))
                                    },
                                )
                            },
                        ),
                    )
            }

        val session = Session()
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
            FilesTheme {
                CompositionLocalProvider(LocalSlotRenderer provides pluginManager) {
                    DesktopPickerFooter()
                }
            }
        }

        composeTestRule.onNodeWithText("Open").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("Primary").assertIsDisplayed()
        composeTestRule.onNodeWithTag("Secondary").assertIsDisplayed()
    }

    /**
     * Verifies that content registered for [SingleSlot.PickerFooterMainContent] is displayed
     * correctly within the footer.
     */
    @Test
    fun mainContentIsDisplayed() {
        val testPlugin =
            object : Plugin {
                override val id = "test_plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PickerFooterMainContent,
                            content = {
                                PluginContent(
                                    id = "test_main_content",
                                    priority = Order.FIRST,
                                    content = {
                                         Text(
                                            "Main Content",
                                            modifier = Modifier.testTag("MainContent"),
                                        )
                                    },
                                )
                            },
                        ),
                    )
            }

        val session = Session()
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
            FilesTheme {
                CompositionLocalProvider(LocalSlotRenderer provides pluginManager) {
                    DesktopPickerFooter()
                }
            }
        }

        composeTestRule.onNodeWithText("Main Content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("MainContent").assertIsDisplayed()
    }
}
