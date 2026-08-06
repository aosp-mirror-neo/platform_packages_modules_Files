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
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Upsert
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.SortDirection
import com.android.filesapp.shared.SortState

@Entity(
    tableName = "items",
    primaryKeys = ["queryKey", "source", "internalId", "userId"],
    indices =
        [
            Index(value = ["queryKey", "displayName", "internalId"]),
            Index(value = ["queryKey", "lastModifiedMs", "internalId"]),
            Index(value = ["queryKey", "size", "internalId"]),
        ],
)
data class ItemEntity(
    val queryKey: String,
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
        return when (Pair(sortState.dimension, sortState.direction)) {
            Pair(Column.NAME, SortDirection.ASCENDING) -> observeItemsByNameAsc(queryKey)
            Pair(Column.NAME, SortDirection.DESCENDING) -> observeItemsByNameDesc(queryKey)
            Pair(Column.MODIFIED, SortDirection.DESCENDING) -> observeItemsByDateDesc(queryKey)
            Pair(Column.MODIFIED, SortDirection.ASCENDING) -> observeItemsByDateAsc(queryKey)
            Pair(Column.SIZE, SortDirection.DESCENDING) -> observeItemsBySizeDesc(queryKey)
            Pair(Column.SIZE, SortDirection.ASCENDING) -> observeItemsBySizeAsc(queryKey)
            else -> observeItemsByDateDesc(queryKey)
        }
    }

    @Query("SELECT * FROM items WHERE queryKey = :queryKey")
    suspend fun getItemsForQuery(queryKey: String): List<ItemEntity>

    @Upsert suspend fun upsertAll(items: List<ItemEntity>)

    @Query(
        "DELETE FROM items WHERE queryKey = :queryKey AND source = :source AND rowUpdatedNs < :thresholdNs"
    )
    suspend fun deleteOrphans(queryKey: String, source: String, thresholdNs: Long)

    @Query("DELETE FROM items WHERE queryKey = :queryKey AND source = :source")
    suspend fun deleteQuerySource(queryKey: String, source: String)

    @Query("DELETE FROM items WHERE queryKey = :queryKey") suspend fun deleteQuery(queryKey: String)

    /** Atomically updates query cache for multiple sources in a single transaction. */
    @Transaction
    suspend fun updateQueryMultipleSources(
        queryKey: String,
        updates: Map<String, List<ItemEntity>>,
    ) {
        val updateTimeNs = System.nanoTime()

        for ((source, items) in updates) {
            if (items.isEmpty()) {
                deleteQuerySource(queryKey, source)
            } else {
                val itemsToUpsert = items.map { it.copy(rowUpdatedNs = updateTimeNs) }
                upsertAll(itemsToUpsert)
                deleteOrphans(queryKey, source, updateTimeNs)
            }
        }
    }

    /**
     * Atomically updates query cache by upserting new/modified items and purging orphan items that
     * no longer exist in the query.
     */
    suspend fun updateQueryItems(queryKey: String, source: String, items: List<ItemEntity>) {
        updateQueryMultipleSources(queryKey, mapOf(source to items))
    }
}

class CacheDatabaseConverters {
    @TypeConverter
    fun toPackedItemType(value: Int): PackedItemType {
        return when (value) {
            0 -> PackedItemType.Root
            1 -> PackedItemType.Directory
            2 -> PackedItemType.File
            else -> throw IllegalArgumentException("Unknown PackedItemType value: $value")
        }
    }

    @TypeConverter
    fun fromPackedItemType(type: PackedItemType): Int {
        return type.value
    }
}

@Database(entities = [ItemEntity::class], version = 1, exportSchema = false)
@TypeConverters(CacheDatabaseConverters::class)
abstract class CacheDatabase : RoomDatabase() {
    abstract fun cacheDatabaseDao(): CacheDatabaseDao
}
