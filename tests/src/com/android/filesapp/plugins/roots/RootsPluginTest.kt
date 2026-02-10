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

package com.android.filesapp.plugins.roots

import androidx.compose.runtime.key
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.filesapp.core.PluginManager
import com.android.filesapp.plugins.roots.data.RootItem
import com.android.filesapp.plugins.roots.data.RootsDataSource
import com.android.filesapp.shared.plugin.MultiSlot
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RootsPluginTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val testDispatcher = UnconfinedTestDispatcher()

    @Test
    fun produceContent_isStable_whenDataIsIdentical() {
        var compositionCount = 0
        val rootsFlow = MutableStateFlow(listOf(createRoot(title = "Documents")))

        // Pass the fake directly into the primary constructor
        val dataSource = FakeRootsDataSource(rootsFlow)
        val plugin = RootsPlugin(context, testDispatcher, dataSource)
        val pluginManager = PluginManager(setOf(plugin))

        composeTestRule.setContent {
            val items = pluginManager.generateContentForSlot(MultiSlot.SIDEBAR_ITEMS, 10)
            items.forEach { item ->
                key(item.id) {
                    compositionCount++
                    item.content()
                }
            }
        }

        composeTestRule.waitForIdle()
        val initialCount = compositionCount

        // Emit new RootItem instances with the same key/title.
        composeTestRule.runOnUiThread { rootsFlow.value = listOf(createRoot(title = "Documents")) }
        composeTestRule.waitForIdle()

        // Composition count remains 1 because the item was already cached.
        assertThat(compositionCount).isEqualTo(initialCount)
    }

    @Test
    fun produceContent_recomposes_whenTitleIsRenamed() {
        var compositionCount = 0
        val rootsFlow = MutableStateFlow(listOf(createRoot(title = "Documents")))

        val dataSource = FakeRootsDataSource(rootsFlow)
        val plugin = RootsPlugin(context, testDispatcher, dataSource)
        val pluginManager = PluginManager(setOf(plugin))

        composeTestRule.setContent {
            val items = pluginManager.generateContentForSlot(MultiSlot.SIDEBAR_ITEMS, 10)
            items.forEach { item ->
                key(item.id) {
                    compositionCount++
                    item.content()
                }
            }
        }

        composeTestRule.waitForIdle()
        assertThat(compositionCount).isEqualTo(1)

        // A rename ensures the value misses the cache and recomposes with the new name used.
        composeTestRule.runOnUiThread {
            rootsFlow.value = listOf(createRoot(title = "Updated Documents"))
        }
        composeTestRule.waitForIdle()

        // Count should be 2 because a rename requires a new PluginContent.
        assertThat(compositionCount).isEqualTo(2)
    }

    private fun createRoot(
        authority: String = "com.android.providers.downloads",
        rootId: String = "downloads",
        title: String,
    ) =
        RootItem(
            authority = authority,
            rootId = rootId,
            title = title,
            summary = null,
            iconUri = null,
            documentId = null,
        )

    private class FakeRootsDataSource(override val roots: MutableStateFlow<List<RootItem>>) :
        RootsDataSource(
            InstrumentationRegistry.getInstrumentation().targetContext,
            UnconfinedTestDispatcher(),
        )
}
