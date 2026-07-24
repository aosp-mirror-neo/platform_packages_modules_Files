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

import androidx.paging.PagingSource
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.SortDirection
import com.android.filesapp.shared.SortState
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CacheDatabaseDaoTest {

    private lateinit var database: CacheDatabase
    private lateinit var dao: CacheDatabaseDao

    @Before
    fun createDb() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database =
            Room.inMemoryDatabaseBuilder(context, CacheDatabase::class.java)
                .allowMainThreadQueries()
                .build()
        dao = database.cacheDatabaseDao()
    }

    @After
    fun closeDb() {
        database.close()
    }

    private fun createTestItem(
        queryKey: String,
        id: String,
        name: String,
        size: Long = 100L,
        lastModifiedMs: Long = 1000L,
        source: String = "filesystem",
        mimeType: String? = "text/plain",
        userId: Int = 0,
    ): ItemEntity {
        val packedItem =
            PackedItem(
                type = PackedItemType.File,
                itemId = ItemId(DataSourceName(source), id, userId),
                displayName = name,
                size = size,
                lastModifiedMs = lastModifiedMs,
                mimeType = mimeType,
            )
        return ItemEntity(queryKey = queryKey, packedItem = packedItem, rowUpdatedNs = 0L)
    }

    private suspend fun <K : Any, V : Any> PagingSource<K, V>.loadAll(): List<V> {
        val loadResult =
            this.load(
                PagingSource.LoadParams.Refresh(
                    key = null,
                    loadSize = 100,
                    placeholdersEnabled = false,
                )
            )
        return (loadResult as PagingSource.LoadResult.Page).data
    }

    @Test
    fun testUpdateQueryItems_upsertsAndPurgesOrphans() = runBlocking {
        val queryKey = "u0:test_folder"
        val item1 = createTestItem(queryKey, "/path/file1.txt", "file1.txt", 100L, 1000L)
        val item2 = createTestItem(queryKey, "/path/file2.txt", "file2.txt", 200L, 2000L)
        val item3 = createTestItem(queryKey, "/path/file3.txt", "file3.txt", 300L, 3000L)

        // 1. Initial insert of item1 and item2
        dao.updateQueryItems(queryKey, "filesystem", listOf(item1, item2))

        // 2. Refresh query with item2 modified, item1 removed (orphan), and item3 added
        val item2Updated =
            item2.copy(packedItem = item2.packedItem.copy(displayName = "file2_renamed.txt"))
        dao.updateQueryItems(queryKey, "filesystem", listOf(item2Updated, item3))

        // 3. Verify item1 (orphan) was deleted, item2 was updated, and item3 was added
        val loadedItems =
            dao.observeItemsQuery(queryKey, SortState(Column.NAME, SortDirection.ASCENDING))
                .loadAll()

        assertEquals(2, loadedItems.size)
        assertEquals("file2_renamed.txt", loadedItems[0].packedItem.displayName)
        assertEquals("file3.txt", loadedItems[1].packedItem.displayName)
    }

    @Test
    fun testObserveItemsQuery_sortsByName() = runBlocking {
        val queryKey = "u0:sort_name"
        val itemA = createTestItem(queryKey, "/a", "Alpha", 10L, 100L)
        val itemB = createTestItem(queryKey, "/b", "Beta", 20L, 200L)

        dao.updateQueryItems(queryKey, "filesystem", listOf(itemB, itemA))

        // Test Ascending Name Sort
        val ascItems =
            dao.observeItemsQuery(queryKey, SortState(Column.NAME, SortDirection.ASCENDING))
                .loadAll()
        assertEquals("Alpha", ascItems[0].packedItem.displayName)
        assertEquals("Beta", ascItems[1].packedItem.displayName)

        // Test Descending Name Sort
        val descItems =
            dao.observeItemsQuery(queryKey, SortState(Column.NAME, SortDirection.DESCENDING))
                .loadAll()
        assertEquals("Beta", descItems[0].packedItem.displayName)
        assertEquals("Alpha", descItems[1].packedItem.displayName)
    }

    @Test
    fun testObserveItemsQuery_sortsByDateAndSize() = runBlocking {
        val queryKey = "u0:sort_date_size"
        val oldSmall = createTestItem(queryKey, "/1", "Doc1", 10L, 1000L)
        val newBig = createTestItem(queryKey, "/2", "Doc2", 500L, 9000L)

        dao.updateQueryItems(queryKey, "filesystem", listOf(oldSmall, newBig))

        // Test Date Modified (DESC)
        val dateItems =
            dao.observeItemsQuery(queryKey, SortState(Column.MODIFIED, SortDirection.DESCENDING))
                .loadAll()
        assertEquals("Doc2", dateItems[0].packedItem.displayName)

        // Test Size (ASC)
        val sizeItems =
            dao.observeItemsQuery(queryKey, SortState(Column.SIZE, SortDirection.ASCENDING))
                .loadAll()
        assertEquals("Doc1", sizeItems[0].packedItem.displayName)
    }

    @Test
    fun testDeleteQuery_isolatesQueryIds() = runBlocking {
        val query1 = "u0:folder1"
        val query2 = "u0:folder2"
        val item1 = createTestItem(query1, "/f1", "F1")
        val item2 = createTestItem(query2, "/f2", "F2")

        dao.updateQueryItems(query1, "filesystem", listOf(item1))
        dao.updateQueryItems(query2, "filesystem", listOf(item2))

        // Delete query1
        dao.deleteQuery(query1)

        // Verify query1 is empty and query2 remains intact
        val page1 =
            dao.observeItemsQuery(query1, SortState(Column.NAME, SortDirection.ASCENDING)).loadAll()
        val page2 =
            dao.observeItemsQuery(query2, SortState(Column.NAME, SortDirection.ASCENDING)).loadAll()

        assertEquals(0, page1.size)
        assertEquals(1, page2.size)
    }
}
