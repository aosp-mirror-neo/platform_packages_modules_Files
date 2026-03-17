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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.filesapp.clients.core.PluginManager
import com.android.filesapp.clients.plugins.roots.data.RootItem
import com.android.filesapp.clients.plugins.roots.data.RootsDataSource
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RootsPluginTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()
    private val rootsFlow = MutableStateFlow(emptyList<RootItem>())
    private var compositionCount = 0

    private val navigator = mock<Navigator>()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        whenever(navigator.currentRoute).thenReturn(MutableStateFlow(null))

        val dataSource = FakeRootsDataSource(rootsFlow)
        val plugin =
            RootsPlugin(
                dataSource,
                testDispatcher,
                CoroutineScope(SupervisorJob() + testDispatcher),
            )
        val pluginManager = PluginManager(setOf(plugin))

        composeTestRule.setContent {
            CompositionLocalProvider(LocalNavigator provides navigator) {
                val items = pluginManager.generateContentForSlot(MultiSlot.SIDEBAR_ITEMS, 10)
                items.forEach { item ->
                    key(item.id) {
                        compositionCount++
                        item.content()
                    }
                }
            }
        }

        // We must advance the scheduler on the main thread because collectAsStateWithLifecycle
        // interacts with LifecycleRegistry, which enforces main-thread access for adding/removing
        // observers.
        composeTestRule.runOnUiThread { testDispatcher.scheduler.advanceUntilIdle() }
        composeTestRule.waitForIdle()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun produceContent_isStable_whenDataIsIdentical() {
        // Initial load
        updateRootsAndFlush(listOf(createRoot(title = "Documents")))
        val initialCount = compositionCount
        assertThat(initialCount).isEqualTo(1)

        // Emit new instances with identical data.
        updateRootsAndFlush(listOf(createRoot(title = "Documents")))

        // The cache should prevent recomposition.
        assertThat(compositionCount).isEqualTo(initialCount)
    }

    @Test
    fun produceContent_recomposes_whenTitleIsRenamed() {
        updateRootsAndFlush(listOf(createRoot(title = "Documents")))
        assertThat(compositionCount).isEqualTo(1)

        // Emit new instance with the same rootId but a different name.
        updateRootsAndFlush(listOf(createRoot(title = "Updated Documents")))

        // The cache should miss and cause a recomposition.
        assertThat(compositionCount).isEqualTo(2)
    }

    /**
     * Coordinates flow emissions with the compose clock by flushing the test dispatcher and
     * advancing the main clock to ensure state changes are fully processed before idling.
     */
    private fun updateRootsAndFlush(newRoots: List<RootItem>) {
        composeTestRule.runOnUiThread { rootsFlow.value = newRoots }
        // The RootsPlugin uses a 300ms throttle delay in its rootsFlow. We must advance the virtual
        // clock by at least this much to ensure the emission is processed by the transform
        // operator. We do this on the main thread because lifecycle operations (triggered by the
        // flow collection) require main-thread access.
        composeTestRule.runOnUiThread {
            testDispatcher.scheduler.advanceTimeBy(300)
            testDispatcher.scheduler.advanceUntilIdle()
        }

        // Also advance the Compose main clock to ensure recomposition is triggered.
        composeTestRule.mainClock.advanceTimeBy(300)
        composeTestRule.waitForIdle()
    }

    private fun createRoot(title: String) =
        RootItem(
            authority = "com.android.providers.downloads",
            rootId = "downloads",
            title = title,
            documentId = "downloads",
            summary = null,
            iconUri = null,
        )

    private class FakeRootsDataSource(override val roots: MutableStateFlow<List<RootItem>>) :
        RootsDataSource(InstrumentationRegistry.getInstrumentation().targetContext)
}
