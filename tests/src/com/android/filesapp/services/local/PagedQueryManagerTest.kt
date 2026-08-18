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
import com.android.filesapp.services.local.database.QueryDescriptor
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.ItemId
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.spy
import org.mockito.kotlin.times
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class)
class PagedQueryManagerTest {

    private val userHandle = UserHandle.of(0)
    private val sourceA = DataSourceName("source_a")
    private val sourceB = DataSourceName("source_b")
    private val rootA1 = ItemId(sourceA, "root-a1", 0)
    private val rootB1 = ItemId(sourceB, "root-b1", 0)
    private val testDispatcher = StandardTestDispatcher()

    private lateinit var database: CacheDatabase
    private lateinit var spyDao: CacheDatabaseDao
    private lateinit var queryManager: PagedQueryManager

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = DbTestUtils.createInMemoryDb(context, testDispatcher.asExecutor())
        spyDao = spy(database.cacheDatabaseDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun TestScope.createManager(): PagedQueryManager {
        return PagedQueryManager(backgroundScope, spyDao)
    }

    private fun createItem(source: DataSourceName, id: String, title: String): PackedItem {
        return PackedItem(
            type = PackedItemType.File,
            itemId = ItemId(source, id, userHandle.identifier),
            displayName = title,
            size = 100L,
            lastModifiedMs = 1000L,
            mimeType = "text/plain",
        )
    }

    @Test
    fun query_singleSource_writesToDatabase() =
        runTest(testDispatcher) {
            val manager = createManager()
            val descriptor = QueryDescriptor.forRecents(userHandle)
            val fetchFlow = MutableSharedFlow<List<PerRootQueryResult>>(extraBufferCapacity = 10)

            val pagingFlow =
                manager.query(
                    descriptor = descriptor,
                    queryLambda = { fetchFlow },
                    pagingConfig = PagingConfig(pageSize = 20),
                )

            val item1 = createItem(sourceA, "1", "File 1")
            val item2 = createItem(sourceA, "2", "File 2")

            val items = pagingFlow.asSnapshot {
                fetchFlow.emit(listOf(PerRootQueryResult(rootA1, listOf(item1, item2))))
                testScheduler.advanceUntilIdle()
            }

            assertThat(items).hasSize(2)
            assertThat(items.map { it.displayName }).containsExactly("File 1", "File 2")

            verify(spyDao, times(1)).updateQueryMultipleSources(any(), any())
        }

    @Test
    fun query_multipleSources_writesToDatabase() =
        runTest(testDispatcher) {
            val manager = createManager()
            val descriptor = QueryDescriptor.forRecents(userHandle)
            val fetchFlow = MutableSharedFlow<List<PerRootQueryResult>>(extraBufferCapacity = 10)

            val pagingFlow =
                manager.query(
                    descriptor = descriptor,
                    queryLambda = { fetchFlow },
                    pagingConfig = PagingConfig(pageSize = 20),
                )

            val itemA = createItem(sourceA, "a", "File A")
            val itemB = createItem(sourceB, "b", "File B")

            val items = pagingFlow.asSnapshot {
                fetchFlow.emit(
                    listOf(
                        PerRootQueryResult(rootA1, listOf(itemA)),
                        PerRootQueryResult(rootB1, listOf(itemB)),
                    )
                )
                testScheduler.advanceUntilIdle()
            }

            assertThat(items).hasSize(2)
            assertThat(items.map { it.displayName }).containsExactly("File A", "File B")

            verify(spyDao, times(1)).updateQueryMultipleSources(any(), any())
        }

    @Test
    fun query_updatedData_updatesDatabase() =
        runTest(testDispatcher) {
            val manager = createManager()
            val descriptor = QueryDescriptor.forRecents(userHandle)
            val fetchFlow = MutableSharedFlow<List<PerRootQueryResult>>(extraBufferCapacity = 10)

            val pagingFlow =
                manager.query(
                    descriptor = descriptor,
                    queryLambda = { fetchFlow },
                    pagingConfig = PagingConfig(pageSize = 20),
                )

            val item1 = createItem(sourceA, "1", "File 1")

            // 1st emission
            var items = pagingFlow.asSnapshot {
                fetchFlow.emit(listOf(PerRootQueryResult(rootA1, listOf(item1))))
                testScheduler.advanceUntilIdle()
            }
            assertThat(items).hasSize(1)
            assertThat(items[0].size).isEqualTo(100L)

            // 2nd emission (modified file size)
            val item1Modified = item1.copy(size = 500L)
            items = pagingFlow.asSnapshot {
                fetchFlow.emit(listOf(PerRootQueryResult(rootA1, listOf(item1Modified))))
                testScheduler.advanceUntilIdle()
            }
            assertThat(items).hasSize(1)
            assertThat(items[0].size).isEqualTo(500L)

            // Verify DB write happened twice (since data changed)
            verify(spyDao, times(2)).updateQueryMultipleSources(any(), any())
        }

    @Test
    fun query_removedSource_clearsDatabase() =
        runTest(testDispatcher) {
            val manager = createManager()
            val descriptor = QueryDescriptor.forRecents(userHandle)
            val fetchFlow = MutableSharedFlow<List<PerRootQueryResult>>(extraBufferCapacity = 10)

            val pagingFlow =
                manager.query(
                    descriptor = descriptor,
                    queryLambda = { fetchFlow },
                    pagingConfig = PagingConfig(pageSize = 20),
                )

            val itemA = createItem(sourceA, "a", "File A")
            val itemB = createItem(sourceB, "b", "File B")

            val items = pagingFlow.asSnapshot {
                // 1st emission: both sources present
                fetchFlow.emit(
                    listOf(
                        PerRootQueryResult(rootA1, listOf(itemA)),
                        PerRootQueryResult(rootB1, listOf(itemB)),
                    )
                )
                testScheduler.advanceUntilIdle()

                // 2nd emission: sourceB is removed (explicitly emit empty list)
                fetchFlow.emit(
                    listOf(
                        PerRootQueryResult(rootA1, listOf(itemA)),
                        PerRootQueryResult(rootB1, emptyList()),
                    )
                )
                testScheduler.advanceUntilIdle()
            }

            // Verify only sourceA items remain in the final snapshot
            assertThat(items).hasSize(1)
            assertThat(items[0].displayName).isEqualTo("File A")

            // Verify DB write happened twice
            verify(spyDao, times(2)).updateQueryMultipleSources(any(), any())
        }
}
