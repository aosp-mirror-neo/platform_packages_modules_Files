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
import androidx.room3.ColumnTypeConverter
import androidx.room3.ColumnTypeConverters
import androidx.room3.Dao
import androidx.room3.DaoReturnTypeConverters
import androidx.room3.Database
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.Query
import androidx.room3.RoomDatabase
import androidx.room3.Transaction
import androidx.room3.Upsert
import androidx.room3.paging.PagingSourceDaoReturnTypeConverter
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.SortDirection
import com.android.filesapp.shared.SortState

@Entity(
    tableName = "items",
    primaryKeys = ["queryKey", "rootId", "source", "internalId", "userId"],
    indices =
        [
            Index(value = ["queryKey", "displayName", "internalId"]),
            Index(value = ["queryKey", "lastModifiedMs", "internalId"]),
            Index(value = ["queryKey", "size", "internalId"]),
        ],
)
data class ItemEntity(
    val queryKey: String,
    // The root ID is used to update a subset of a query for multi-source updates where results
    // arrive at different times.
    val rootId: String,
    @Embedded val packedItem: PackedItem,
    val rowUpdatedNs: Long,
)

@Dao
interface CacheDatabaseDao {

    @Query(
        "SELECT * FROM items WHERE queryKey = :queryKey ORDER BY displayName COLLATE UNICODE ASC, internalId ASC"
    )
    fun observeItemsByNameAsc(queryKey: String): PagingSource<Int, ItemEntity>

    @Query(
        "SELECT * FROM items WHERE queryKey = :queryKey ORDER BY displayName COLLATE UNICODE DESC, internalId ASC"
    )
    fun observeItemsByNameDesc(queryKey: String): PagingSource<Int, ItemEntity>

    @Query(
        "SELECT * FROM items WHERE queryKey = :queryKey ORDER BY lastModifiedMs DESC, internalId ASC"
    )
    fun observeItemsByDateDesc(queryKey: String): PagingSource<Int, ItemEntity>

    @Query(
        "SELECT * FROM items WHERE queryKey = :queryKey ORDER BY lastModifiedMs ASC, internalId ASC"
    )
    fun observeItemsByDateAsc(queryKey: String): PagingSource<Int, ItemEntity>

    @Query("SELECT * FROM items WHERE queryKey = :queryKey ORDER BY size DESC, internalId ASC")
    fun observeItemsBySizeDesc(queryKey: String): PagingSource<Int, ItemEntity>

    @Query("SELECT * FROM items WHERE queryKey = :queryKey ORDER BY size ASC, internalId ASC")
    fun observeItemsBySizeAsc(queryKey: String): PagingSource<Int, ItemEntity>

    fun observeItemsQuery(queryKey: String, sortState: SortState): PagingSource<Int, ItemEntity> {
        return when (sortState) {
            SortState(Column.NAME, SortDirection.ASCENDING) -> observeItemsByNameAsc(queryKey)
            SortState(Column.NAME, SortDirection.DESCENDING) -> observeItemsByNameDesc(queryKey)
            SortState(Column.MODIFIED, SortDirection.DESCENDING) -> observeItemsByDateDesc(queryKey)
            SortState(Column.MODIFIED, SortDirection.ASCENDING) -> observeItemsByDateAsc(queryKey)
            SortState(Column.SIZE, SortDirection.DESCENDING) -> observeItemsBySizeDesc(queryKey)
            SortState(Column.SIZE, SortDirection.ASCENDING) -> observeItemsBySizeAsc(queryKey)
            else -> observeItemsByDateDesc(queryKey)
        }
    }

    @Query("SELECT * FROM items WHERE queryKey = :queryKey")
    suspend fun getItemsForQuery(queryKey: String): List<ItemEntity>

    @Upsert suspend fun upsertAll(items: List<ItemEntity>)

    @Query(
        "DELETE FROM items WHERE queryKey = :queryKey AND rootId = :rootId AND rowUpdatedNs < :thresholdNs"
    )
    suspend fun deleteOrphans(queryKey: String, rootId: String, thresholdNs: Long)

    @Query("DELETE FROM items WHERE queryKey = :queryKey AND rootId = :rootId")
    suspend fun deleteQueryRoot(queryKey: String, rootId: String)

    @Query("DELETE FROM items WHERE queryKey = :queryKey") suspend fun deleteQuery(queryKey: String)

    /** Atomically updates query cache for multiple roots in a single transaction. */
    @Transaction
    suspend fun updateQueryMultipleSources(queryKey: String, updates: List<PerRootQueryResult>) {
        // TODO(b/540207282): This only works for in-memory databases. System.nanoTime is monotonic,
        // but can be inconsistent between reboots, so when/if we add persistent databases, we'd
        // have to think of something else here.
        val updateTimeNs = System.nanoTime()

        for (update in updates) {
            val rootId = update.rootId.toString()
            val items = update.items
            if (items.isEmpty()) {
                deleteQueryRoot(queryKey, rootId)
            } else {
                val entities = items.map { ItemEntity(queryKey, rootId, it, updateTimeNs) }
                upsertAll(entities)
                deleteOrphans(queryKey, rootId, updateTimeNs)
            }
        }
    }

    /**
     * Atomically updates query cache by upserting new/modified items and purging orphan items that
     * no longer exist in the query.
     */
    suspend fun updateQueryItems(queryKey: String, rootId: ItemId, items: List<PackedItem>) {
        updateQueryMultipleSources(queryKey, listOf(PerRootQueryResult(rootId, items)))
    }
}

class CacheDatabaseConverters {
    @ColumnTypeConverter
    fun toPackedItemType(value: Int): PackedItemType {
        return when (value) {
            0 -> PackedItemType.Root
            1 -> PackedItemType.Directory
            2 -> PackedItemType.File
            else -> throw IllegalArgumentException("Unknown PackedItemType value: $value")
        }
    }

    @ColumnTypeConverter
    fun fromPackedItemType(type: PackedItemType): Int {
        return type.value
    }
}

@Database(entities = [ItemEntity::class], version = 1, exportSchema = false)
@DaoReturnTypeConverters(PagingSourceDaoReturnTypeConverter::class)
@ColumnTypeConverters(CacheDatabaseConverters::class)
abstract class CacheDatabase : RoomDatabase() {
    abstract fun cacheDatabaseDao(): CacheDatabaseDao
}
