/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.filesapp.core

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.plugin.MultiSlot
import com.android.filesapp.shared.plugin.MultiSlotRegistration
import com.android.filesapp.shared.plugin.Order
import com.android.filesapp.shared.plugin.Plugin
import com.android.filesapp.shared.plugin.PluginContent
import com.android.filesapp.shared.plugin.SingleSlot
import com.android.filesapp.shared.plugin.SlotRegistration
import com.android.filesapp.tests.FilesAppTestModule
import com.android.filesapp.tests.HiltTestActivity
import com.google.common.truth.Truth.assertThat
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.flowOf
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class PluginManagerTest {

    @Module @InstallIn(SingletonComponent::class) class TestModule : FilesAppTestModule()

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule(activityClass = HiltTestActivity::class.java)

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @Test
    fun contentForSlot_showsCorrectContent() {
        val testPlugin =
            object : Plugin {
                override val id = "test_plugin"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PRIMARY_TOP_BAR_SLOT,
                            content = {
                                PluginContent(
                                    id = "test_content",
                                    priority = Order.FIRST,
                                    content = { Text("Hello Plugin!") },
                                )
                            },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(testPlugin))

        composeTestRule.setContent {
            pluginManager.contentForSlot(SingleSlot.PRIMARY_TOP_BAR_SLOT, maxItems = Int.MAX_VALUE)
        }

        composeTestRule.onNodeWithText("Hello Plugin!").assertExists()
    }

    @Test
    fun contentForSlot_respectsPriorityOrder() {
        val pluginFirst =
            object : Plugin {
                override val id = "plugin_first"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PRIMARY_TOP_BAR_SLOT,
                            content = {
                                PluginContent(
                                    id = "content_first",
                                    priority = Order.FIRST,
                                    content = { Text("First Priority") },
                                )
                            },
                        )
                    )
            }
        val pluginSecond =
            object : Plugin {
                override val id = "plugin_second"
                override val slotRegistrations =
                    listOf(
                        SlotRegistration(
                            type = SingleSlot.PRIMARY_TOP_BAR_SLOT,
                            content = {
                                PluginContent(
                                    id = "content_second",
                                    priority = Order.SECOND,
                                    content = { Text("Second Priority") },
                                )
                            },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(pluginFirst, pluginSecond))

        composeTestRule.setContent {
            pluginManager.contentForSlot(SingleSlot.PRIMARY_TOP_BAR_SLOT, maxItems = 1)
        }

        composeTestRule.onNodeWithText("First Priority").assertExists()
        composeTestRule.onNodeWithText("Second Priority").assertDoesNotExist()
    }

    @Test
    fun generateContentForSlot_showsCorrectContent() {
        val testPlugin =
            object : Plugin {
                override val id = "test_plugin"
                override val multiSlotRegistrations =
                    listOf(
                        MultiSlotRegistration(
                            type = MultiSlot.SIDEBAR_ITEMS,
                            produceContent = {
                                flowOf(
                                    listOf(
                                        PluginContent(
                                            id = "test_content",
                                            priority = Order.FIRST,
                                            content = { Text("Hello Plugin!") },
                                        )
                                    )
                                )
                            },
                        )
                    )
            }

        val pluginManager = PluginManager(setOf(testPlugin))

        var items: List<PluginContent> = emptyList()
        composeTestRule.setContent {
            items =
                pluginManager.generateContentForSlot(
                    MultiSlot.SIDEBAR_ITEMS,
                    maxItems = Int.MAX_VALUE,
                )
        }
        composeTestRule.waitForIdle()

        assertThat(items).hasSize(1)
        assertThat(items.first().id).isEqualTo("test_content")
    }
}
