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

package com.android.filesapp.tests

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.PluginModule
import com.android.filesapp.shared.plugin.MultiSlot
import com.android.filesapp.shared.plugin.MultiSlotRegistration
import com.android.filesapp.shared.plugin.Order
import com.android.filesapp.shared.plugin.Plugin
import com.android.filesapp.shared.plugin.PluginContent
import com.android.filesapp.shared.plugin.PluginManager
import com.android.filesapp.shared.plugin.PluginRegistrationFactory
import com.android.filesapp.shared.plugin.SingleSlot
import com.android.filesapp.shared.plugin.SlotRegistration
import com.google.common.truth.Truth.assertThat
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.flowOf
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@UninstallModules(PluginModule::class)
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
                override val slotRegistrations = listOf(
                    SlotRegistration(
                        type = SingleSlot.PRIMARY_TOP_BAR_SLOT,
                        content = {
                            PluginContent(
                                id = "test_content",
                                priority = Order.FIRST,
                                content = { Text("Hello Plugin!") },
                            )
                        }
                    )
                )
            }

        val pluginManager =
            PluginManager(
                listOf(
                    object : PluginRegistrationFactory {
                        override fun isEnabled() = true

                        override fun createPlugin() = testPlugin
                    }
                )
            )

        composeTestRule.setContent { pluginManager.contentForSlot(SingleSlot.PRIMARY_TOP_BAR_SLOT) }

        composeTestRule.onNodeWithText("Hello Plugin!").assertExists()
    }

    @Test
    fun generateContentForSlot_showsCorrectContent() {
        val testPlugin =
            object : Plugin {
                override val id = "test_plugin"
                override val multiSlotRegistrations = listOf(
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
                        }
                    )
                )
            }

        val pluginManager =
            PluginManager(
                listOf(
                    object : PluginRegistrationFactory {
                        override fun isEnabled() = true

                        override fun createPlugin() = testPlugin
                    }
                )
            )

        var items: List<PluginContent> = emptyList()
        composeTestRule.setContent {
            items = pluginManager.generateContentForSlot(MultiSlot.SIDEBAR_ITEMS)
        }
        composeTestRule.waitForIdle()

        assertThat(items).hasSize(1)
        assertThat(items.first().id).isEqualTo("test_content")
    }
}
