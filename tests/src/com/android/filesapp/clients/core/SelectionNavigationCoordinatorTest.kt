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

package com.android.filesapp.clients.core

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.selection.SelectionImpl
import com.android.filesapp.shared.Item
import com.android.filesapp.tests.helpers.createTestFile
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
class SelectionNavigationCoordinatorTest {

    @Test
    fun primaryRouteChanges_exceptFirst_clearsSelection() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        val testScope = TestScope(testDispatcher)

        val primaryRouteFlow = MutableStateFlow<Route?>(null)
        val navigator = mock<Navigator> { on { primaryRoute } doReturn primaryRouteFlow }
        val selection = SelectionImpl<Item>()
        // Initialize coordinator
        val coordinator = SelectionNavigationCoordinator(navigator, selection, testScope)

        // Add an item to selection
        val item = createTestFile("item1")
        selection.toggle(item)
        assertThat(selection.state.value.items).isNotEmpty()

        // Fast forward through the initial (ignored) route emission
        primaryRouteFlow.value = Route.Home
        testScheduler.advanceUntilIdle()

        // Push a new primary route which should trigger clear()
        primaryRouteFlow.value = Route.TestChild
        testScheduler.advanceUntilIdle()

        // Selection should be cleared
        assertThat(selection.state.value.items).isEmpty()
    }
}
