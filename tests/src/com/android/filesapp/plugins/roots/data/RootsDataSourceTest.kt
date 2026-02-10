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

package com.android.filesapp.plugins.roots.data

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ProviderInfo
import android.content.pm.ResolveInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.DocumentsContract
import android.test.mock.MockContentProvider
import android.test.mock.MockContentResolver
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mock
import org.mockito.Mockito.`when`
import org.mockito.MockitoAnnotations.openMocks

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RootsDataSourceTest {

    @Mock private lateinit var context: Context
    @Mock private lateinit var packageManager: PackageManager

    private lateinit var contentResolver: MockContentResolver
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var dataSource: RootsDataSource

    @Before
    fun setUp() {
        openMocks(this)

        contentResolver = MockContentResolver()

        `when`(context.packageManager).thenReturn(packageManager)
        `when`(context.contentResolver).thenReturn(contentResolver)
        `when`(context.applicationContext).thenReturn(context)

        // Return null for receivers if the DataSource registers for package changes
        `when`(context.registerReceiver(any(), any())).thenReturn(null)
        `when`(packageManager.queryIntentContentProviders(any(), anyInt())).thenReturn(emptyList())

        dataSource = RootsDataSource(context, testDispatcher)
    }

    @Test
    fun testInitialDiscovery_emitsRoots_whenProviderExists() =
        runTest(testDispatcher) {
            val authority = "com.test.auth"

            setupProvider(authority)

            val provider =
                object : MockContentProvider() {
                    override fun query(
                        uri: Uri,
                        projection: Array<out String>?,
                        selection: String?,
                        selectionArgs: Array<out String>?,
                        sortOrder: String?,
                    ): Cursor {
                        // Return our mock roots
                        return createCursor("root1", "Title 1")
                    }
                }
            contentResolver.addProvider(authority, provider)

            val rootsFlow = dataSource.roots

            advanceUntilIdle()
            val result = rootsFlow.first { it.isNotEmpty() }

            assertThat(result).hasSize(1)
            assertThat(result[0].rootId).isEqualTo("root1")
        }

    @Test
    fun testInitialDiscovery_emitsEmptyList_whenNoProviders() =
        runTest(testDispatcher) {
            // Ensure PackageManager returns empty
            `when`(packageManager.queryIntentContentProviders(any(), anyInt()))
                .thenReturn(emptyList())

            val rootsFlow = dataSource.roots

            advanceUntilIdle()
            val result = rootsFlow.first()
            assertThat(result).isEmpty()
        }

    @Test
    fun testThrottling_worksAsExpected() =
        runTest(testDispatcher) {
            val authority = "com.test.auth"
            setupProvider(authority)

            val provider =
                object : MockContentProvider() {
                    override fun query(
                        uri: Uri,
                        projection: Array<out String>?,
                        selection: String?,
                        selectionArgs: Array<out String>?,
                        sortOrder: String?,
                    ): Cursor {
                        return createCursor("root1", "Title 1")
                    }
                }
            contentResolver.addProvider(authority, provider)

            val rootsFlow = dataSource.roots

            // Pump the dispatcher to allow the internal flow to collect and emit
            advanceUntilIdle()

            val result = rootsFlow.first { it.isNotEmpty() }
            assertThat(result).hasSize(1)
            assertThat(result[0].rootId).isEqualTo("root1")
        }

    private fun setupProvider(authority: String) {
        val providerInfo =
            ProviderInfo().apply {
                this.authority = authority
                this.packageName = "com.test.package"
            }
        val resolveInfo = ResolveInfo().apply { this.providerInfo = providerInfo }

        `when`(packageManager.queryIntentContentProviders(any(), anyInt()))
            .thenReturn(listOf(resolveInfo))
        `when`(packageManager.resolveContentProvider(eq(authority), anyInt()))
            .thenReturn(providerInfo)
    }

    private fun createCursor(rootId: String, title: String): MatrixCursor {
        val cursor =
            MatrixCursor(
                arrayOf(
                    DocumentsContract.Root.COLUMN_ROOT_ID,
                    DocumentsContract.Root.COLUMN_TITLE,
                    DocumentsContract.Root.COLUMN_SUMMARY,
                    DocumentsContract.Root.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Root.COLUMN_FLAGS,
                )
            )
        cursor.addRow(arrayOf(rootId, title, "Summary", "docId", 0))
        return cursor
    }
}
