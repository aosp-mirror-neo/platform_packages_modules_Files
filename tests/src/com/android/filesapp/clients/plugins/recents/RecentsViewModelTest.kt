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

package com.android.filesapp.clients.plugins.recents

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.testing.asPagingSourceFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.LocalServiceForActiveUser
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.ParentQueryable
import com.android.filesapp.shared.localservice.PagedQueryResult
import com.android.filesapp.shared.localservice.Query
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RecentsViewModelTest {

    private val mockConnector = mock<LocalServiceForActiveUserConnector>()
    private val navigator = mock<Navigator>()
    private val primaryRoute = MutableStateFlow<Route?>(Route.Recents)
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        whenever(navigator.primaryRoute).doReturn(primaryRoute)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun uiState_populatedWhenServiceReturnsResults() = runTest {
        val item: Item =
            File(
                id = ItemId(DataSourceName("source"), "id", 0),
                displayName = "Test File",
                lastModifiedMs = 123456789L,
                mimeType = MimeType.File.Type("text", "plain"),
                size = 1024L,
                capabilities = ItemCapabilities.with(parentQueryable = ParentQueryable { mock() }),
            )
        val mockService = mock<LocalServiceForActiveUser>()
        whenever(mockService.query(eq(Query.Recents), any()))
            .thenReturn(
                PagedQueryResult(
                    Pager(
                            config = PagingConfig(pageSize = 20),
                            pagingSourceFactory = listOf(item).asPagingSourceFactory(),
                        )
                        .flow
                )
            )
        val serviceFlow = MutableStateFlow(mockService)
        doReturn(serviceFlow).whenever(mockConnector).service

        val viewModel = RecentsViewModel(navigator, mockConnector)

        // TODO(b/466858418): Switch to asSnapshot when we have access to androidx.paging.testing
        // library.
        val pagingData = viewModel.uiState.itemsState.items.first()
        assertThat(pagingData).isNotNull()
    }
}
