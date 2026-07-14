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
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.testing.asSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.localservice.LocalServiceConnector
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
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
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
    private val userMonitorState =
        MutableStateFlow(UserProfileState(mock { on { handle } doReturn fakeHandle }, emptyList()))
    private val testDispatcher = StandardTestDispatcher()
    private val serviceFlow = MutableStateFlow<LocalService?>(localService)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        whenever(localServiceConnector.service).thenReturn(serviceFlow)
        whenever(userMonitor.state).thenReturn(userMonitorState)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun debounce_onlyLastQueryEmitted() =
        runTest(testDispatcher) {
            val fakeItem = mock<Item>()

            val fakePagingSource =
                object : PagingSource<Int, Item>() {
                    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Item> {
                        return LoadResult.Page(
                            data = listOf(fakeItem),
                            prevKey = null,
                            nextKey = null,
                        )
                    }

                    override fun getRefreshKey(state: PagingState<Int, Item>): Int? = null
                }

            val queryResult =
                mock<PagedQueryResult> { on { pagingSourceFactory } doReturn { fakePagingSource } }

            whenever(localService.query(anyOrNull(), anyOrNull())).thenReturn(queryResult)
            val viewModel = SearchViewModel(localServiceConnector, userMonitor)

            // Launch a concurrent coroutine to drive the inputs
            val inputJob = launch {
                viewModel.onQueryChange("a")
                delay(100.milliseconds) // delay() yields and advances the virtual test clock
                viewModel.onQueryChange("ab")
                delay(100.milliseconds)
                viewModel.onQueryChange("abc")
                delay(350.milliseconds) // Advance past the 300ms debounce window
            }

            // Subscribe to the cached flow, wait for the inputJob to trigger the emission, and
            // captures the final loaded list.
            val items = viewModel.searchResults.asSnapshot()

            // Ensure the input actions finished completely.
            inputJob.join()

            // Verify exactly one call reached the service with the final query, despite 3 queries
            // happening during the timeframe (e.g. "a", "ab", "abc").
            verify(localService, times(1)).query(eq(fakeHandle), eq(Query.Search("abc")))
            assertEquals(listOf(fakeItem), items)
        }

    @Test
    fun toggleFilters_updatesShowFilters() {
        val viewModel = SearchViewModel(localServiceConnector, userMonitor)
        assertEquals(false, viewModel.showFilters.value)

        viewModel.toggleFilters()
        assertEquals(true, viewModel.showFilters.value)

        viewModel.toggleFilters()
        assertEquals(false, viewModel.showFilters.value)
    }
}
