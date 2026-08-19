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

package com.android.filesapp.services.local

import android.os.UserHandle
import androidx.paging.PagingConfig
import androidx.paging.testing.asSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.SortDirection
import com.android.filesapp.shared.SortState
import com.android.filesapp.shared.localservice.LoadingResponse
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class)
class ChildrenQueryableTest {

    private val userHandle = UserHandle.of(0)
    private val sourceName = DataSourceName("test_source")
    private val parentId = ItemId(sourceName, "parent_folder", userHandle.identifier)
    private val testDispatcher = StandardTestDispatcher()

    private lateinit var database: CacheDatabase
    private lateinit var dao: CacheDatabaseDao
    private val mockDataSource: DataSource = mock {
        on { userHandle } doReturn userHandle
        on { sourceName } doReturn sourceName
    }

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = DbTestUtils.createInMemoryDb(context, testDispatcher.asExecutor())
        dao = database.cacheDatabaseDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun TestScope.createManager(): PagedQueryManager {
        return PagedQueryManager(backgroundScope, dao)
    }

    private fun createPackedItem(id: String, name: String): PackedItem {
        return PackedItem(
            type = PackedItemType.File,
            itemId = ItemId(sourceName, id, userHandle.identifier),
            displayName = name,
            size = 100L,
            lastModifiedMs = 1000L,
            mimeType = "text/plain",
        )
    }

    @Test
    fun children_queriesPagedQueryManager_hydratesAndReturnsItems() =
        runTest(testDispatcher) {
            val manager = createManager()
            val queryable = ChildrenQueryable(manager, mockDataSource, parentId)
            val packedItem1 = createPackedItem("item1", "File 1")
            val packedItem2 = createPackedItem("item2", "File 2")

            val mockItem1: Item = mock { on { displayName } doReturn "File 1" }
            val mockItem2: Item = mock { on { displayName } doReturn "File 2" }

            whenever(mockDataSource.children(parentId))
                .thenReturn(flowOf(LoadingResponse.Success(listOf(packedItem1, packedItem2))))
            whenever(mockDataSource.hydrate(packedItem1)).thenReturn(mockItem1)
            whenever(mockDataSource.hydrate(packedItem2)).thenReturn(mockItem2)

            val pagingResult =
                queryable.children(
                    sortState = SortState(Column.NAME, SortDirection.ASCENDING),
                    pagingConfig = PagingConfig(pageSize = 20),
                )

            val items = pagingResult.pagingData.asSnapshot { testScheduler.advanceUntilIdle() }

            assertThat(items).hasSize(2)
            assertThat(items.map { it.displayName }).containsExactly("File 1", "File 2")
        }
}
