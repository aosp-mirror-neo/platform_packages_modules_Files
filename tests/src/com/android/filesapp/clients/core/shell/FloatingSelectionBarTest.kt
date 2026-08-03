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

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.configuration.LocalRuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.plugin.LocalSlotRenderer
import com.android.filesapp.clients.shared.plugin.SlotRenderer
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionImpl
import com.android.filesapp.shared.Item
import com.android.filesapp.tests.helpers.createTestFile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class FloatingSelectionBarTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val selection = SelectionImpl<Item>()
    private val slotRenderer = mock<SlotRenderer>()
    private val navigator = mock<Navigator>()

    /**
     * A test helper that abstracts the setup for [FloatingSelectionBar] including the necessary
     * [CompositionLocalProvider]s.
     */
    private fun withFloatingSelectionBar(
        selection: Selection<Item> = this.selection,
        slotRenderer: SlotRenderer = this.slotRenderer,
        navigator: Navigator = this.navigator,
        runtimeConfiguration: RuntimeConfiguration = RuntimeConfiguration(),
        block: () -> Unit,
    ) {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalSelection provides selection,
                LocalSlotRenderer provides slotRenderer,
                LocalNavigator provides navigator,
                LocalRuntimeConfiguration provides runtimeConfiguration,
            ) {
                Box { FloatingSelectionBar() }
            }
        }
        block()
    }

    @Test
    fun hidden_whenSelectionIsEmpty() {
        withFloatingSelectionBar {
            composeTestRule.onNodeWithContentDescription("Clear selection").assertDoesNotExist()
        }
    }

    @Test
    fun visible_whenSelectionIsNotEmpty() {
        val testFile = createTestFile(id = "1", displayName = "test.txt")
        selection.toggle(testFile)

        withFloatingSelectionBar { composeTestRule.onNodeWithText("1").assertExists() }
    }
}
