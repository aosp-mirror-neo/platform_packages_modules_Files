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

package com.android.filesapp.services.local.fake

import android.graphics.Color
import android.os.UserHandle
import androidx.core.graphics.drawable.toDrawable
import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.android.filesapp.shared.Container
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.ParentQueryable
import com.android.filesapp.shared.capability.Queryable
import com.android.filesapp.shared.capability.SourceAttributable

private val fakeSourceAttributable = SourceAttributable {
    Result.success(requireNotNull(Color.GRAY.toDrawable().constantState))
}

/** Generates items infinitely as long as the UI requests them. */
class EndlessPagingSource(
    private val userHandle: UserHandle,
    private val sourceName: DataSourceName,
    private val parent: Container,
) : PagingSource<Int, Item>() {

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Item> {
        val pageNumber = params.key ?: 0
        val loadSize = params.loadSize

        val items =
            (0 until loadSize).map { index ->
                val fileNumber = (pageNumber * loadSize) + index
                File(
                    id =
                        ItemId(
                            sourceName,
                            "${parent.id.internalId}/endless_file_$fileNumber",
                            userHandle.identifier,
                        ),
                    displayName = "Endless File $fileNumber.txt",
                    lastModifiedMs = System.currentTimeMillis(),
                    mimeType = MimeType.File.Type("text", "plain"),
                    size = 1024L,
                    capabilities =
                        ItemCapabilities.with(
                            parentQueryable = { parent },
                            sourceAttributable = fakeSourceAttributable,
                        ),
                )
            }

        return LoadResult.Page(
            data = items,
            prevKey = if (pageNumber > 0) pageNumber - 1 else null,
            nextKey = pageNumber + 1,
        )
    }

    override fun getRefreshKey(state: PagingState<Int, Item>): Int? = null
}

/** Generates items from a static list of configurations. */
class StaticPagingSource(
    private val userHandle: UserHandle,
    private val sourceName: DataSourceName,
    private val parent: Container,
    private val children: List<FakeNodeConfig>,
    private val queryableFactory: (FakeNodeConfig, ItemId) -> Queryable?,
) : PagingSource<Int, Item>() {

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Item> {
        val pageNumber = params.key ?: 0
        val loadSize = params.loadSize
        val startOffset = pageNumber * loadSize

        if (startOffset >= children.size) {
            return LoadResult.Page(emptyList(), prevKey = null, nextKey = null)
        }

        val itemsToTake = minOf(loadSize, children.size - startOffset)
        val pagedConfigs = children.subList(startOffset, startOffset + itemsToTake)

        val items = pagedConfigs.map { config ->
            val itemId =
                ItemId(
                    sourceName,
                    "${parent.id.internalId}/${config.name}".trim('/'),
                    userHandle.identifier,
                )
            when (config) {
                is FakeFileConfig ->
                    File(
                        id = itemId,
                        displayName = config.name,
                        lastModifiedMs = System.currentTimeMillis(),
                        mimeType = config.mimeType,
                        size = config.bytes,
                        capabilities =
                            ItemCapabilities.with(
                                parentQueryable = { parent },
                                sourceAttributable = fakeSourceAttributable,
                            ),
                    )
                else ->
                    Directory(
                        id = itemId,
                        displayName = config.name,
                        lastModifiedMs = System.currentTimeMillis(),
                        capabilities =
                            ItemCapabilities.with(
                                queryable = queryableFactory(config, itemId),
                                parentQueryable = { parent },
                                sourceAttributable = fakeSourceAttributable,
                            ),
                    )
            }
        }

        return LoadResult.Page(
            data = items,
            prevKey = if (pageNumber > 0) pageNumber - 1 else null,
            nextKey = if (startOffset + itemsToTake < children.size) pageNumber + 1 else null,
        )
    }

    override fun getRefreshKey(state: PagingState<Int, Item>): Int? = null
}

/** Generates exactly [maxSize] items. */
class SizedPagingSource(
    private val userHandle: UserHandle,
    private val sourceName: DataSourceName,
    private val parent: Container,
    private val maxSize: Int,
) : PagingSource<Int, Item>() {

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Item> {
        val pageNumber = params.key ?: 0
        val loadSize = params.loadSize
        val startOffset = pageNumber * loadSize

        if (startOffset >= maxSize) {
            return LoadResult.Page(emptyList(), prevKey = null, nextKey = null)
        }

        val itemsToGenerate = minOf(loadSize, maxSize - startOffset)
        val items =
            (0 until itemsToGenerate).map { index ->
                val fileNumber = startOffset + index
                val parentPath = parent?.id?.internalId ?: "root"
                File(
                    id =
                        ItemId(
                            sourceName,
                            "$parentPath/sized_file_$fileNumber",
                            userHandle.identifier,
                        ),
                    displayName = "Generated File $fileNumber.txt",
                    lastModifiedMs = System.currentTimeMillis(),
                    mimeType = MimeType.File.Type("text", "plain"),
                    size = 512L,
                    capabilities =
                        ItemCapabilities.with(
                            parentQueryable = ParentQueryable { parent },
                            sourceAttributable = fakeSourceAttributable,
                        ),
                )
            }

        return LoadResult.Page(
            data = items,
            prevKey = if (pageNumber > 0) pageNumber - 1 else null,
            nextKey = if (startOffset + itemsToGenerate < maxSize) pageNumber + 1 else null,
        )
    }

    override fun getRefreshKey(state: PagingState<Int, Item>): Int? = null
}

/** Immediately returns [error] to test failure UI states. */
class ErrorPagingSource(private val error: Throwable) : PagingSource<Int, Item>() {

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Item> {
        return LoadResult.Error(error)
    }

    override fun getRefreshKey(state: PagingState<Int, Item>): Int? = null
}

/** Generates items from a static list of [Item] objects. */
class ItemListPagingSource(private val items: List<Item>) : PagingSource<Int, Item>() {

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Item> {
        val pageNumber = params.key ?: 0
        val loadSize = params.loadSize
        val startOffset = pageNumber * loadSize

        if (startOffset >= items.size) {
            return LoadResult.Page(emptyList(), prevKey = null, nextKey = null)
        }

        val endOffset = minOf(startOffset + loadSize, items.size)
        val pagedItems = items.subList(startOffset, endOffset)

        return LoadResult.Page(
            data = pagedItems,
            prevKey = if (pageNumber > 0) pageNumber - 1 else null,
            nextKey = if (endOffset < items.size) pageNumber + 1 else null,
        )
    }

    override fun getRefreshKey(state: PagingState<Int, Item>): Int? = null
}
