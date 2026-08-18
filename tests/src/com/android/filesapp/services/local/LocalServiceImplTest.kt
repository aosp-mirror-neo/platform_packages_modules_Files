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
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.filesapp.services.local.operations.FileOperationManager
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.VersionedMap
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LoadingResponse
import com.google.common.truth.Correspondence.from
import com.google.common.truth.IterableSubject
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalCoroutinesApi::class)
class LocalServiceImplTest {

    private val userHandle = UserHandle.of(0)
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var dataSourceProvider: FakeDataSourceProvider
    private val fileOperationManager: FileOperationManager = mock()
    private lateinit var database: CacheDatabase

    @Before
    fun setUp() {
        dataSourceProvider = FakeDataSourceProvider()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = DbTestUtils.createInMemoryDb(context, testDispatcher.asExecutor())
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun createRoot(source: String, id: String, title: String): PackedItem {
        return PackedItem(
            type = PackedItemType.Root,
            itemId = ItemId(DataSourceName(source), id, 0),
            displayName = title,
            size = null,
            lastModifiedMs = null,
            mimeType = null,
            totalBytes = 1000L,
            availableBytes = 123L,
        )
    }

    private fun IterableSubject.isRootsList(vararg expectedRoots: String) {
        comparingElementsUsing(
                from<Root, String>(
                    { actual, expected -> actual?.displayName == expected },
                    "equals",
                )
            )
            .containsExactlyElementsIn(expectedRoots)
    }

    @Test
    fun testObserveRoots_changes() =
        runTest(testDispatcher) {
            val localService =
                LocalServiceImpl(
                    dataSourceProvider,
                    backgroundScope,
                    fileOperationManager,
                    PagedQueryManager(backgroundScope, database.cacheDatabaseDao()),
                )
            val rootsChannel = localService.observeRoots(userHandle).produceIn(backgroundScope)

            fun receive(): LoadingResponse<List<Root>> {
                val result = rootsChannel.tryReceive()
                assertWithMessage("channel not empty").that(result.isSuccess).isTrue()
                return result.getOrThrow()
            }

            fun receiveSuccess(): List<Root> {
                val response = receive()
                assertThat(response).isInstanceOf(LoadingResponse.Success::class.java)
                return (response as LoadingResponse.Success).data
            }

            // Initial state.
            assertThat(receive()).isEqualTo(LoadingResponse.Loading(null))

            var dataSources = VersionedMap<DataSourceName, DataSource>()
            suspend fun emitSources(newSources: VersionedMap<DataSourceName, DataSource>) {
                dataSources = newSources
                dataSourceProvider.dataSourcesFlow.emit(dataSources)
            }

            // Add source A.
            val sourceA = DataSourceName("source_a")
            val rootA1 = createRoot("source_a", "root-a1", "A1")
            val rootA2 = createRoot("source_a", "root-a2", "A2")
            val fakeSrcA =
                FakeDataSource(userHandle, sourceA, MutableStateFlow(listOf(rootA1, rootA2)))
            emitSources(dataSources.updated(sourceA to fakeSrcA))

            assertThat(receiveSuccess()).isRootsList("A1", "A2")

            // Add source B.
            val sourceB = DataSourceName("source_b")
            val rootB1 = createRoot("source_b", "root-b1", "B1")
            val rootB2 = createRoot("source_b", "root-b2", "B2")
            val fakeSrcB =
                FakeDataSource(userHandle, sourceB, MutableStateFlow(listOf(rootB1, rootB2)))
            emitSources(dataSources.updated(sourceB to fakeSrcB))

            assertThat(receiveSuccess()).isRootsList("A1", "A2", "B1", "B2")

            // Add source C (one root).
            val sourceC = DataSourceName("source_c")
            val rootC1 = createRoot("source_c", "root-c1", "C1")
            val fakeSrcC = FakeDataSource(userHandle, sourceC, MutableStateFlow(listOf(rootC1)))
            emitSources(dataSources.updated(sourceC to fakeSrcC))

            assertThat(receiveSuccess()).isRootsList("A1", "A2", "B1", "B2", "C1")

            // Add new root to C.
            val rootC2 = createRoot("source_c", "root-c2", "C2")
            fakeSrcC.rootsFlow.value = listOf(rootC1, rootC2)

            assertThat(receiveSuccess()).isRootsList("A1", "A2", "B1", "B2", "C1", "C2")

            // Remove root from B.
            fakeSrcB.rootsFlow.value = listOf(rootB1)

            assertThat(receiveSuccess()).isRootsList("A1", "A2", "B1", "C1", "C2")

            // Update a root in B (title change).
            val rootB1Updated = createRoot("source_b", "root-b1", "B1*")
            fakeSrcB.rootsFlow.value = listOf(rootB1Updated)

            assertThat(receiveSuccess()).isRootsList("A1", "A2", "B1*", "C1", "C2")

            // Update B without changing anything.
            emitSources(dataSources.updated(sourceB to fakeSrcB))
            val response = rootsChannel.tryReceive()

            // TODO
            if (response.isSuccess) {
                val resp = response.getOrThrow()
                if (resp is LoadingResponse.Success) {
                    assertThat(resp.data).isRootsList("A1", "A2", "B1*", "C1", "C2")
                }
            }

            // Remove source A.
            emitSources(dataSources.removed { it == sourceA })

            assertThat(receiveSuccess()).isRootsList("B1*", "C1", "C2")

            // Update C (just C's roots, not C itself).
            val rootC1Updated = createRoot("source_c", "root-c1", "C1*")
            fakeSrcC.rootsFlow.value = listOf(rootC1Updated)

            assertThat(receiveSuccess()).isRootsList("B1*", "C1*")

            // B fails.
            fakeSrcB.flowToReturn = flow { throw IOException("fake query failure") }
            emitSources(dataSources.updated(sourceB to fakeSrcB))

            try {
                // Failure in one source should quietly remove its roots.
                assertThat(receiveSuccess()).isRootsList("C1*")
            } catch (e: IOException) {
                assertWithMessage("Single source failure should not throw").fail()
            }
        }

    @Test
    fun testObserveRoots_filtersDuplicates() =
        runTest(testDispatcher) {
            val localService =
                LocalServiceImpl(
                    dataSourceProvider,
                    backgroundScope,
                    fileOperationManager,
                    PagedQueryManager(backgroundScope, database.cacheDatabaseDao()),
                )
            val rootsChannel = localService.observeRoots(userHandle).produceIn(backgroundScope)

            fun receive(): LoadingResponse<List<Root>> {
                val result = rootsChannel.tryReceive()
                assertWithMessage("channel not empty").that(result.isSuccess).isTrue()
                return result.getOrThrow()
            }

            fun receiveSuccess(): List<Root> {
                val response = receive()
                assertThat(response).isInstanceOf(LoadingResponse.Success::class.java)
                return (response as LoadingResponse.Success).data
            }

            assertThat(receive()).isInstanceOf(LoadingResponse.Loading::class.java)

            val sourceA = DataSourceName("source_a")
            val fakeSrcA = FakeDataSource(userHandle, sourceA)
            val rootA1 = createRoot("source_a", "root-a1", "A1")
            fakeSrcA.rootsFlow.value = listOf(rootA1, rootA1) // Duplicate roots!

            dataSourceProvider.dataSourcesFlow.emit(
                VersionedMap<DataSourceName, DataSource>().updated(sourceA to fakeSrcA)
            )

            val roots = receiveSuccess()
            assertThat(roots).hasSize(1)
            assertThat(roots[0].id).isEqualTo(rootA1.itemId)
        }

    class FakeDataSource(
        override val userHandle: UserHandle,
        override val sourceName: DataSourceName,
        val rootsFlow: MutableStateFlow<List<PackedItem>> = MutableStateFlow(emptyList()),
    ) : DataSource {
        var flowToReturn: Flow<List<PackedItem>> = rootsFlow

        override fun observeRoots(): Flow<List<PackedItem>> = flowToReturn

        override fun resolveItem(itemId: ItemId): FlowResult<PackedItem> {
            TODO("Not implemented")
        }

        override fun children(parentItemId: ItemId): FlowResult<List<PackedItem>> {
            TODO("b/535759198")
        }

        override fun search(
            parentItemId: ItemId,
            searchTerm: String,
        ): FlowResult<List<PackedItem>> {
            TODO("b/535759198")
        }

        override fun recents(rootItemId: ItemId): FlowResult<List<PackedItem>> {
            TODO("b/535759198")
        }

        override fun hydrate(item: PackedItem): Item {
            return Root(
                id = item.itemId,
                displayName = item.displayName,
                lastModifiedMs = null,
                totalBytes = item.totalBytes,
                availableBytes = item.availableBytes,
            )
        }
    }

    class FakeDataSourceProvider : DataSourceProvider {
        val dataSourcesFlow =
            MutableSharedFlow<VersionedMap<DataSourceName, DataSource>>(extraBufferCapacity = 10)

        override fun observeDataSources(
            userHandle: UserHandle
        ): Flow<VersionedMap<DataSourceName, DataSource>> = dataSourcesFlow
    }
}
