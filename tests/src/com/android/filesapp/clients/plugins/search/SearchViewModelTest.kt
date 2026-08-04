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

package com.android.filesapp.clients.plugins.search

import android.os.UserHandle
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.testing.asPagingSourceFactory
import androidx.paging.testing.asSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.localservice.LocalServiceConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.user.UserMonitor
import com.android.filesapp.clients.shared.user.UserProfileState
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.localservice.LocalService
import com.android.filesapp.shared.localservice.PagedQueryResult
import com.android.filesapp.shared.localservice.Query
import junit.framework.TestCase.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SearchViewModelTest {

    private val localServiceConnector = mock<LocalServiceConnector>()
    private val userMonitor = mock<UserMonitor>()
    private val localService = mock<LocalService>()
    private val fakeHandle = mock<UserHandle>()
    private val navigator = mock<Navigator>()
    private val activeRoute = MutableStateFlow<Route?>(Route.Home)
    private val userMonitorState =
        MutableStateFlow(UserProfileState(mock { on { handle } doReturn fakeHandle }, emptyList()))
    private val testDispatcher = StandardTestDispatcher()
    private val serviceFlow = MutableStateFlow<LocalService?>(localService)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        whenever(localServiceConnector.service).thenReturn(serviceFlow)
        whenever(userMonitor.state).thenReturn(userMonitorState)
        whenever(navigator.activeRoute).thenReturn(activeRoute)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun debounce_onlyLastQueryEmitted() =
        runTest(testDispatcher) {
            val fakeItem = mock<Item>()
            val queryResult =
                PagedQueryResult(
                    Pager(
                            config = PagingConfig(pageSize = 20),
                            pagingSourceFactory = listOf(fakeItem).asPagingSourceFactory(),
                        )
                        .flow
                )

            whenever(localService.query(anyOrNull(), anyOrNull(), anyOrNull()))
                .thenReturn(queryResult)
            val viewModel = SearchViewModel(localServiceConnector, userMonitor, navigator)

            // Launch a concurrent coroutine to drive the inputs
            val inputJob = launch {
                viewModel.onQueryTextChange("a")
                delay(100.milliseconds) // delay() yields and advances the virtual test clock
                viewModel.onQueryTextChange("ab")
                delay(100.milliseconds)
                viewModel.onQueryTextChange("abc")
                delay(350.milliseconds) // Advance past the 300ms debounce window
            }

            // Subscribe to the cached flow, wait for the inputJob to trigger the emission, and
            // captures the final loaded list.
            val items = viewModel.searchResults.asSnapshot()

            // Ensure the input actions finished completely.
            inputJob.join()

            // Verify exactly one call reached the service with the final query, despite 3 queries
            // happening during the timeframe (e.g. "a", "ab", "abc").
            verify(localService, times(1))
                .query(eq(fakeHandle), eq(Query.Search("abc")), argThat { pageSize == 20 })
            assertEquals(listOf(fakeItem), items)
        }

    @Test
    fun toggleFilters_updatesShowFilters() {
        val viewModel = SearchViewModel(localServiceConnector, userMonitor, navigator)
        assertEquals(false, viewModel.showFilters.value)

        viewModel.toggleFilters()
        assertEquals(true, viewModel.showFilters.value)

        viewModel.toggleFilters()
        assertEquals(false, viewModel.showFilters.value)
    }

    @Test
    fun clearSearchTerm_triggersNavigateUp() =
        runTest(testDispatcher) {
            val viewModel = SearchViewModel(localServiceConnector, userMonitor, navigator)
            activeRoute.value = Route.Home

            // Advance initial setup
            testDispatcher.scheduler.runCurrent()

            // Trigger a search
            viewModel.onQueryTextChange("a")
            testDispatcher.scheduler.advanceTimeBy(300.milliseconds)
            testDispatcher.scheduler.runCurrent()

            // Wait for query evaluation
            verify(navigator).navigate(eq(Route.Search), anyOrNull())

            // Simulate the navigator executing our request
            activeRoute.value = Route.Search

            // Clear the search term
            viewModel.onQueryTextChange("")
            testDispatcher.scheduler.advanceTimeBy(300.milliseconds)
            testDispatcher.scheduler.runCurrent()

            verify(navigator).navigateUp()
        }

    @Test
    fun init_whenOnSearchRoute_doesNotTriggerNavigateUp() =
        runTest(testDispatcher) {
            activeRoute.value = Route.Search

            val viewModel = SearchViewModel(localServiceConnector, userMonitor, navigator)
            testDispatcher.scheduler.runCurrent()

            verify(navigator, never()).navigateUp()
        }
}
