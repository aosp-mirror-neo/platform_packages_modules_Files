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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshots.Snapshot
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.testing.asPagingSourceFactory
import androidx.paging.testing.asSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.LocalServiceForActiveUser
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.launcher.ItemLauncher
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.Searchable
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.PagedQueryResult
import com.android.filesapp.shared.localservice.Query
import com.android.filesapp.shared.localservice.ResolveTarget
import com.android.filesapp.tests.helpers.createTestDirectory
import com.android.filesapp.tests.helpers.createTestFile
import com.google.common.truth.Truth.assertThat
import junit.framework.TestCase.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argThat
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SearchViewModelTest {

    private val localServiceConnector = mock<LocalServiceForActiveUserConnector>()
    private val localService = mock<LocalServiceForActiveUser>()
    private val navigator = mock<Navigator>()
    private val session = Session()
    private val itemLauncher = mock<ItemLauncher>()
    private val activeRoute = MutableStateFlow<Route?>(Route.Home)
    private val testDispatcher = StandardTestDispatcher()
    private val serviceFlow = MutableStateFlow<LocalServiceForActiveUser?>(localService)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        whenever(localServiceConnector.service).thenReturn(serviceFlow)
        whenever(navigator.activeRoute).thenReturn(activeRoute)
        whenever(navigator.primaryRoute).thenReturn(activeRoute)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() =
        SearchViewModel(localServiceConnector, navigator, session, itemLauncher)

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

            whenever(localService.query(anyOrNull(), anyOrNull())).thenReturn(queryResult)
            activeRoute.value = Route.Search
            val viewModel = createViewModel()

            typeAndNotify(viewModel.textFieldState, "a", 100)
            typeAndNotify(viewModel.textFieldState, "ab", 100)
            typeAndNotify(viewModel.textFieldState, "abc", 350)

            val items = viewModel.searchResults.asSnapshot()

            // Verify exactly one call reached the service with the final query, despite 3 queries
            // happening during the timeframe (e.g. "a", "ab", "abc").
            verify(localService, times(1))
                .query(eq(Query.Search("abc")), argThat { pageSize == 20 })
            verify(localService, never()).query(eq(Query.Search("a")), anyOrNull())
            verify(localService, never()).query(eq(Query.Search("ab")), anyOrNull())
            assertEquals(listOf(fakeItem), items)
        }

    /**
     * Write [text] to [textFieldState] and force scheduler synchronization.
     *
     * Force the viewModel to process snapshot state changes before advancing virtual time.
     */
    private suspend fun typeAndNotify(
        textFieldState: TextFieldState,
        text: String,
        delayAfterMs: Long,
    ) {
        Snapshot.withMutableSnapshot { textFieldState.edit { replace(0, length, text) } }
        Snapshot.sendApplyNotifications()
        testDispatcher.scheduler.runCurrent()
        delay(delayAfterMs)
        testDispatcher.scheduler.runCurrent()
    }

    @Test
    fun toggleFilters_updatesShowFilters() {
        val viewModel = createViewModel()
        assertEquals(false, viewModel.showFilters.value)

        viewModel.toggleFilters()
        assertEquals(true, viewModel.showFilters.value)

        viewModel.toggleFilters()
        assertEquals(false, viewModel.showFilters.value)
    }

    @Test
    fun init_whenOnSearchRoute_doesNotTriggerNavigateUp() =
        runTest(testDispatcher) {
            activeRoute.value = Route.Search

            val viewModel = createViewModel()
            testDispatcher.scheduler.runCurrent()

            verify(navigator, never()).navigateUp()
        }

    @Test
    fun navigateAwayFromSearch_clearsSearchTerm() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            activeRoute.value = Route.Search
            testDispatcher.scheduler.runCurrent()

            // Trigger a search by writing to hoisted state
            Snapshot.withMutableSnapshot {
                viewModel.textFieldState.edit { replace(0, length, "vac") }
            }
            Snapshot.sendApplyNotifications()
            testDispatcher.scheduler.runCurrent()

            // Navigate away
            activeRoute.value = Route.Home
            testDispatcher.scheduler.runCurrent()

            // Verify textFieldState is empty
            assertEquals("", viewModel.textFieldState.text.toString())
        }

    @Test
    fun searchScope_onHomeRoute_defaultsToEverywhere() =
        runTest(testDispatcher) {
            activeRoute.value = Route.Home
            val viewModel = createViewModel()
            backgroundScope.launch { viewModel.searchScope.collect() }
            backgroundScope.launch { viewModel.availableScopes.collect() }
            testDispatcher.scheduler.runCurrent()

            assertThat(viewModel.searchScope.value).isEqualTo(SearchScope.Everywhere)
            assertThat(viewModel.availableScopes.value).containsExactly(SearchScope.Everywhere)
        }

    @Test
    fun searchScope_onDirectoryRoute_withSearchableCapability_setsCurrentDirectoryScope() =
        runTest(testDispatcher) {
            val mockSearchable = mock<Searchable>()
            val directoryItem =
                createTestDirectory(
                    displayName = "Downloads",
                    capabilities = ItemCapabilities.with(searchable = mockSearchable),
                )
            whenever(localService.resolve(ResolveTarget.ItemId(directoryItem.id)))
                .thenReturn(flowOf(LoadingResponse.Success(directoryItem)))

            activeRoute.value = Route.Directory(directoryItem.id)
            val viewModel = createViewModel()
            backgroundScope.launch { viewModel.searchScope.collect() }
            backgroundScope.launch { viewModel.availableScopes.collect() }
            testDispatcher.scheduler.runCurrent()

            assertThat(viewModel.searchScope.value)
                .isEqualTo(SearchScope.CurrentDirectory(directoryItem.displayName, mockSearchable))
            assertThat(viewModel.availableScopes.value)
                .containsExactly(
                    SearchScope.CurrentDirectory(directoryItem.displayName, mockSearchable),
                    SearchScope.Everywhere,
                )
                .inOrder()
        }

    @Test
    fun searchScope_onDirectoryRoute_withoutSearchableCapability_setsEverywhereScope() =
        runTest(testDispatcher) {
            val directoryItem =
                createTestDirectory(
                    displayName = "Downloads",
                    capabilities = ItemCapabilities.with(searchable = null),
                )
            whenever(localService.resolve(ResolveTarget.ItemId(directoryItem.id)))
                .thenReturn(flowOf(LoadingResponse.Success(directoryItem)))

            activeRoute.value = Route.Directory(directoryItem.id)
            val viewModel = createViewModel()
            backgroundScope.launch { viewModel.searchScope.collect() }
            backgroundScope.launch { viewModel.availableScopes.collect() }
            testDispatcher.scheduler.runCurrent()

            assertThat(viewModel.searchScope.value).isEqualTo(SearchScope.Everywhere)
            assertThat(viewModel.availableScopes.value).containsExactly(SearchScope.Everywhere)
        }

    @Test
    fun searchScope_transitionToSearchRoute_preservesDirectoryScope() =
        runTest(testDispatcher) {
            val mockSearchable = mock<Searchable>()
            val directoryItem =
                createTestDirectory(
                    displayName = "Pictures",
                    capabilities = ItemCapabilities.with(searchable = mockSearchable),
                )
            whenever(localService.resolve(ResolveTarget.ItemId(directoryItem.id)))
                .thenReturn(flowOf(LoadingResponse.Success(directoryItem)))

            activeRoute.value = Route.Directory(directoryItem.id)
            val viewModel = createViewModel()
            backgroundScope.launch { viewModel.searchScope.collect() }
            testDispatcher.scheduler.runCurrent()

            assertThat(viewModel.searchScope.value)
                .isEqualTo(SearchScope.CurrentDirectory(directoryItem.displayName, mockSearchable))

            // Transition from Directory to Search route.
            activeRoute.value = Route.Search
            testDispatcher.scheduler.runCurrent()

            // Preserves the directory search scope while on Search route.
            assertThat(viewModel.searchScope.value)
                .isEqualTo(SearchScope.CurrentDirectory(directoryItem.displayName, mockSearchable))
        }

    @Test
    fun searchScope_whenServiceReEmitsOnSearchRoute_retainsDirectoryScope() =
        runTest(testDispatcher) {
            val mockSearchable = mock<Searchable>()
            val directoryItem =
                createTestDirectory(
                    displayName = "Pictures",
                    capabilities = ItemCapabilities.with(searchable = mockSearchable),
                )
            whenever(localService.resolve(ResolveTarget.ItemId(directoryItem.id)))
                .thenReturn(flowOf(LoadingResponse.Success(directoryItem)))

            activeRoute.value = Route.Directory(directoryItem.id)
            val viewModel = createViewModel()
            backgroundScope.launch { viewModel.searchScope.collect() }
            testDispatcher.scheduler.runCurrent()

            assertThat(viewModel.searchScope.value)
                .isEqualTo(SearchScope.CurrentDirectory(directoryItem.displayName, mockSearchable))

            // Transition from Directory to Search route.
            activeRoute.value = Route.Search
            testDispatcher.scheduler.runCurrent()

            // Service re-emits while on Search route.
            serviceFlow.value = localService
            testDispatcher.scheduler.runCurrent()

            // Directory search scope is retained even after service re-emission.
            assertThat(viewModel.searchScope.value)
                .isEqualTo(SearchScope.CurrentDirectory(directoryItem.displayName, mockSearchable))
        }

    @Test
    fun searchResults_withSearchableCapability_executesSearchableSearch() =
        runTest(testDispatcher) {
            val fakeResult = mock<Item>()
            val mockSearchable = mock<Searchable>()
            val queryResult =
                PagedQueryResult(
                    Pager(
                            config = PagingConfig(pageSize = 20),
                            pagingSourceFactory = listOf(fakeResult).asPagingSourceFactory(),
                        )
                        .flow
                )
            whenever(mockSearchable.search(eq("sunset"), anyOrNull())).thenReturn(queryResult)

            val directoryItem =
                createTestDirectory(
                    displayName = "Pictures",
                    capabilities = ItemCapabilities.with(searchable = mockSearchable),
                )
            whenever(localService.resolve(ResolveTarget.ItemId(directoryItem.id)))
                .thenReturn(flowOf(LoadingResponse.Success(directoryItem)))

            activeRoute.value = Route.Directory(directoryItem.id)
            val viewModel = createViewModel()
            backgroundScope.launch { viewModel.searchScope.collect() }
            testDispatcher.scheduler.runCurrent()

            activeRoute.value = Route.Search
            typeAndNotify(viewModel.textFieldState, "sunset", 350)

            val items = viewModel.searchResults.asSnapshot()

            verify(mockSearchable, times(1)).search(eq("sunset"), argThat { pageSize == 20 })
            verify(localService, never()).query(anyOrNull(), anyOrNull())
            assertThat(items).containsExactly(fakeResult)
        }

    @Test
    fun selectScope_overridesSearchScope() =
        runTest(testDispatcher) {
            val mockSearchable = mock<Searchable>()
            val directoryItem =
                createTestDirectory(
                    displayName = "Docs",
                    capabilities = ItemCapabilities.with(searchable = mockSearchable),
                )
            whenever(localService.resolve(ResolveTarget.ItemId(directoryItem.id)))
                .thenReturn(flowOf(LoadingResponse.Success(directoryItem)))

            activeRoute.value = Route.Directory(directoryItem.id)
            val viewModel = createViewModel()
            backgroundScope.launch { viewModel.searchScope.collect() }
            testDispatcher.scheduler.runCurrent()

            assertThat(viewModel.searchScope.value)
                .isEqualTo(SearchScope.CurrentDirectory(directoryItem.displayName, mockSearchable))

            viewModel.selectScope(SearchScope.Everywhere)
            testDispatcher.scheduler.runCurrent()

            assertThat(viewModel.searchScope.value).isEqualTo(SearchScope.Everywhere)
        }

    @Test
    fun searchScope_whenOverrideNotInAvailableScopes_fallsBackToFirstScope() =
        runTest(testDispatcher) {
            val mockSearchable = mock<Searchable>()
            val directoryItem =
                createTestDirectory(
                    displayName = "Docs",
                    capabilities = ItemCapabilities.with(searchable = mockSearchable),
                )
            whenever(localService.resolve(ResolveTarget.ItemId(directoryItem.id)))
                .thenReturn(flowOf(LoadingResponse.Success(directoryItem)))

            activeRoute.value = Route.Directory(directoryItem.id)
            val viewModel = createViewModel()
            backgroundScope.launch { viewModel.searchScope.collect() }
            testDispatcher.scheduler.runCurrent()

            assertThat(viewModel.searchScope.value)
                .isEqualTo(SearchScope.CurrentDirectory(directoryItem.displayName, mockSearchable))

            // Set an override that is not present in availableScopes
            val staleScope = SearchScope.CurrentDirectory("Other", mock<Searchable>())
            viewModel.selectScope(staleScope)
            testDispatcher.scheduler.runCurrent()

            // Falls back to availableScopes.first()
            assertThat(viewModel.searchScope.value)
                .isEqualTo(SearchScope.CurrentDirectory(directoryItem.displayName, mockSearchable))
        }

    @Test
    fun onActivate_withDirectory_navigatesToDirectoryRoute() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            val directory = createTestDirectory(displayName = "Pictures")

            viewModel.onActivate(directory)
            testDispatcher.scheduler.runCurrent()

            verify(navigator).navigate(eq(Route.Directory(directory.id)), any())
        }

    @Test
    fun onActivate_withFile_whenManagerSession_opensFile() =
        runTest(testDispatcher) {
            session.initialize(RuntimeConfiguration(type = SessionType.Manager))
            val viewModel = createViewModel()
            val file = createTestFile(displayName = "vacation.jpg")

            viewModel.onActivate(file)
            testDispatcher.scheduler.runCurrent()

            verify(itemLauncher).open(file)
        }

    @Test
    fun onActivate_withFile_whenPickerSession_doesNotOpenFile() =
        runTest(testDispatcher) {
            session.initialize(RuntimeConfiguration(type = SessionType.OpenDocument))
            val viewModel = createViewModel()
            val file = createTestFile(displayName = "vacation.jpg")

            viewModel.onActivate(file)
            testDispatcher.scheduler.runCurrent()

            verify(itemLauncher, never()).open(file)
        }
}
