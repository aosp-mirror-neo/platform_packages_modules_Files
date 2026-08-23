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
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.SortDirection
import com.android.filesapp.shared.SortState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class)
class CacheDatabaseDaoTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var database: CacheDatabase
    private lateinit var dao: CacheDatabaseDao
    private val rootId = ItemId(DataSourceName("filesystem"), "root", 0)

    @Before
    fun createDb() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = DbTestUtils.createInMemoryDb(context, testDispatcher)
        dao = database.cacheDatabaseDao()
    }

    @After
    fun closeDb() {
        database.close()
    }

    private fun createTestItem(
        id: String,
        name: String,
        size: Long = 100L,
        lastModifiedMs: Long = 1000L,
        source: String = "filesystem",
        mimeType: String? = "text/plain",
        userId: Int = 0,
    ): PackedItem {
        return PackedItem(
            type = PackedItemType.File,
            itemId = ItemId(DataSourceName(source), id, userId),
            displayName = name,
            size = size,
            lastModifiedMs = lastModifiedMs,
            mimeType = mimeType,
        )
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
        val item1 = createTestItem("/path/file1.txt", "file1.txt", 100L, 1000L)
        val item2 = createTestItem("/path/file2.txt", "file2.txt", 200L, 2000L)
        val item3 = createTestItem("/path/file3.txt", "file3.txt", 300L, 3000L)

        // 1. Initial insert of item1 and item2
        dao.updateQueryItems(queryKey, rootId, listOf(item1, item2))

        // 2. Refresh query with item2 modified, item1 removed (orphan), and item3 added
        val item2Updated = item2.copy(displayName = "file2_renamed.txt")
        dao.updateQueryItems(queryKey, rootId, listOf(item2Updated, item3))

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
        val itemA = createTestItem("/a", "Alpha", 10L, 100L)
        val itemB = createTestItem("/b", "Beta", 20L, 200L)

        dao.updateQueryItems(queryKey, rootId, listOf(itemB, itemA))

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
    fun testObserveItemsQuery_sortsByNameUnicodeCaseInsensitive() = runBlocking {
        val queryKey = "u0:sort_name_unicode"
        // In BINARY collation, "Beta" (uppercase) would precede "alpha" (lowercase).
        // With UNICODE collation, "alpha" correctly precedes "Beta".
        val itemA = createTestItem("/a", "alpha", 10L, 100L)
        val itemB = createTestItem("/b", "Beta", 20L, 200L)

        dao.updateQueryItems(queryKey, rootId, listOf(itemB, itemA))

        val ascItems =
            dao.observeItemsQuery(queryKey, SortState(Column.NAME, SortDirection.ASCENDING))
                .loadAll()
        assertEquals("alpha", ascItems[0].packedItem.displayName)
        assertEquals("Beta", ascItems[1].packedItem.displayName)

        val descItems =
            dao.observeItemsQuery(queryKey, SortState(Column.NAME, SortDirection.DESCENDING))
                .loadAll()
        assertEquals("Beta", descItems[0].packedItem.displayName)
        assertEquals("alpha", descItems[1].packedItem.displayName)
    }

    @Test
    fun testObserveItemsQuery_sortsByNameUnicodeNonAscii() = runBlocking {
        val queryKey = "u0:sort_name_unicode_non_ascii"
        // In BINARY collation, ASCII "zebra" (0x7A) precedes non-ASCII "élan" (0xC3 0xA9),
        // and uppercase "Zebra" (0x5A) precedes lowercase "apple" (0x61).
        // With UNICODE collation, items are sorted properly: "apple" < "café" < "élan" < "Zebra".
        val itemApple = createTestItem("/apple", "apple")
        val itemCafe = createTestItem("/cafe", "café")
        val itemElan = createTestItem("/elan", "élan")
        val itemZebra = createTestItem("/zebra", "Zebra")

        dao.updateQueryItems(queryKey, rootId, listOf(itemZebra, itemApple, itemElan, itemCafe))

        val ascItems =
            dao.observeItemsQuery(queryKey, SortState(Column.NAME, SortDirection.ASCENDING))
                .loadAll()
        assertEquals("apple", ascItems[0].packedItem.displayName)
        assertEquals("café", ascItems[1].packedItem.displayName)
        assertEquals("élan", ascItems[2].packedItem.displayName)
        assertEquals("Zebra", ascItems[3].packedItem.displayName)

        val descItems =
            dao.observeItemsQuery(queryKey, SortState(Column.NAME, SortDirection.DESCENDING))
                .loadAll()
        assertEquals("Zebra", descItems[0].packedItem.displayName)
        assertEquals("élan", descItems[1].packedItem.displayName)
        assertEquals("café", descItems[2].packedItem.displayName)
        assertEquals("apple", descItems[3].packedItem.displayName)
    }

    @Test
    fun testObserveItemsQuery_sortsByDateAndSize() = runBlocking {
        val queryKey = "u0:sort_date_size"
        val oldSmall = createTestItem("/1", "Doc1", 10L, 1000L)
        val newBig = createTestItem("/2", "Doc2", 500L, 9000L)

        dao.updateQueryItems(queryKey, rootId, listOf(oldSmall, newBig))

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
        val item1 = createTestItem("/f1", "F1")
        val item2 = createTestItem("/f2", "F2")

        dao.updateQueryItems(query1, rootId, listOf(item1))
        dao.updateQueryItems(query2, rootId, listOf(item2))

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
