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

package com.android.filesapp.clients.plugins.recents.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.data.DocumentsProviderClient
import com.android.filesapp.clients.shared.data.DocumentsProviderResults
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RecentsDataSourceTest {

    private val mockClient = mock<DocumentsProviderClient>()
    private val testDispatcher = StandardTestDispatcher()
    private val dataSource = RecentsDataSource(mockClient, testDispatcher)

    private val placeholderRoot =
        Root(
            id = ItemId("test", "root", 0),
            displayName = "Test Root",
            totalBytes = 0,
            availableBytes = 0,
        )

    private fun testFile(id: String) =
        File(
            id = ItemId("test", id, 0),
            displayName = "file$id",
            parent = placeholderRoot,
            lastModifiedMs = 0,
            mimeType = "text/plain",
            size = 100,
        )

    @Test
    fun items_emitsInitialItems() =
        runTest(testDispatcher) {
            val mockResults = mock<DocumentsProviderResults>()
            val testItems = listOf(testFile("1"))
            whenever(mockResults.createItems()).thenReturn(testItems)
            whenever(mockClient.queryMediaProviderFileRecents()).thenReturn(mockResults)

            val result = dataSource.items.first()

            assertThat(result).isEqualTo(testItems)
        }

    @Test
    fun items_emitsEmptyList_whenResultsAreNull() =
        runTest(testDispatcher) {
            whenever(mockClient.queryMediaProviderFileRecents()).thenReturn(null)

            val result = dataSource.items.first()

            assertThat(result).isEmpty()
        }

    @Test
    fun items_reactsToProviderChanges() =
        runTest(testDispatcher) {
            val mockResults1 = mock<DocumentsProviderResults>()
            val items1 = listOf(testFile("1"))
            whenever(mockResults1.createItems()).thenReturn(items1)

            val mockResults2 = mock<DocumentsProviderResults>()
            val items2 = listOf(testFile("2"))
            whenever(mockResults2.createItems()).thenReturn(items2)

            // Return first results, then second results.
            whenever(mockClient.queryMediaProviderFileRecents())
                .thenReturn(mockResults1)
                .thenReturn(mockResults2)

            val results = mutableListOf<List<Item>>()
            val job = launch { dataSource.items.take(2).toList(results) }

            advanceUntilIdle()
            assertThat(results[0]).isEqualTo(items1)

            advanceUntilIdle()
            assertThat(results[1]).isEqualTo(items2)

            job.cancel()
        }
}
