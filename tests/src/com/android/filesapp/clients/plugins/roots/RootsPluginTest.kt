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

package com.android.filesapp.clients.plugins.roots

import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.core.PluginManager
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.PluginSpec
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.ui.AdaptiveProperties
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import com.android.filesapp.tests.HiltTestActivity
import com.google.common.truth.Truth.assertThat
import dagger.Lazy
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@HiltAndroidTest
class RootsPluginTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule(activityClass = HiltTestActivity::class.java)

    private val testSession = Session()

    private fun Plugin.toSpec(isEnabled: (RuntimeConfiguration) -> Boolean = { true }): PluginSpec =
        PluginSpec(id = this.id, isEnabled = isEnabled, lazyPlugin = Lazy { this })

    @Before
    fun setup() {
        hiltRule.inject()
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun testRootsPlugin_providesBrowseTabAndContent() {
        val rootsPlugin = RootsPlugin()
        val pluginManager = PluginManager(setOf(rootsPlugin.toSpec()), testSession)

        // Verify routes include the tab and the host
        assertThat(pluginManager.routes).contains(Route.Home::class)
        assertThat(pluginManager.routes).contains(Route.Browse::class)

        // Verify Tab Content can be generated
        var tabItems: List<PluginContent> = emptyList()
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAdaptiveProperties provides
                    AdaptiveProperties(
                        windowSizeClass =
                            WindowSizeClass.calculateFromSize(DpSize(1200.dp, 800.dp)),
                        isDesktop = true,
                    )
            ) {
                tabItems =
                    pluginManager.generateContentForSlot(
                        MultiSlot.TabGroupItems,
                        maxItems = Int.MAX_VALUE,
                        primaryRoute = Route.Home,
                    )
            }
        }
        composeTestRule.waitForIdle()
        assertThat(tabItems).hasSize(1)
        assertThat(tabItems[0].id).isEqualTo("browse_tab")

        // Verify Main Content for Browse route
        val content =
            rootsPlugin.slotRegistrations
                .find {
                    it.type == SingleSlot.MainContent &&
                        it.supportedRoutes?.contains(Route.Browse::class) == true
                }
                ?.content()

        assertThat(content).isNotNull()
        assertThat(content?.id).isEqualTo("browse_tab_content")
    }
}
