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

import android.os.UserHandle
import androidx.paging.PagingConfig
import androidx.paging.testing.asSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.Column
import com.android.filesapp.shared.SortDirection
import com.android.filesapp.shared.SortState
import com.android.filesapp.shared.localservice.LoadingResponse
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FakeLocalServiceTest {

    private lateinit var fileSystem: InMemoryFileSystem
    private lateinit var docsProvider: InMemoryDocumentsProvider
    private lateinit var service: FakeLocalService
    private val userHandle = UserHandle.of(0)

    @Before
    fun setUp() {
        fileSystem =
            InMemoryFileSystem(
                listOf(SizedDirectoryConfig("Photos", 10), EndlessDirectoryConfig("Logs"))
            )
        docsProvider = InMemoryDocumentsProvider(listOf(ErrorDirectoryConfig("Broken Root")))
        service = FakeLocalService(fileSystem, docsProvider, simulatedLatencyMs = 0L)
    }

    @Test
    fun roots_returnsSuccess() = runTest {
        val flowResult = service.observeRoots(userHandle)
        val loadResult = flowResult.first { it !is LoadingResponse.Loading }
        assertThat(loadResult).isInstanceOf(LoadingResponse.Success::class.java)
        val page = loadResult as LoadingResponse.Success
        assertThat(page.data).hasSize(3) // 2 from FS, 1 from Docs
        assertThat(page.data.map { it.displayName })
            .containsExactly("Photos", "Logs", "Broken Root")
    }

    @Test
    fun queryable_children_sizedDirectory_returnsCorrectCount() = runTest {
        val flowResult = service.observeRoots(userHandle)
        val loadResult =
            flowResult.first { it !is LoadingResponse.Loading } as LoadingResponse.Success
        val roots = loadResult.data

        val photosRoot = roots.first { it.displayName == "Photos" }
        val queryable = photosRoot.capabilities.queryable
        assertThat(queryable).isNotNull()

        val result =
            queryable!!.children(
                this,
                SortState(Column.NAME, SortDirection.ASCENDING),
                PagingConfig(pageSize = 20),
            )
        val items = result.pagingData.asSnapshot()
        assertThat(items).hasSize(10)
    }

    @Test
    fun queryable_children_errorDirectory_emitsError() = runTest {
        val flowResult = service.observeRoots(userHandle)
        val loadResult =
            flowResult.first { it !is LoadingResponse.Loading } as LoadingResponse.Success
        val roots = loadResult.data

        val brokenRoot = roots.first { it.displayName == "Broken Root" }
        val queryable = brokenRoot.capabilities.queryable

        val result =
            queryable!!.children(
                this,
                SortState(Column.NAME, SortDirection.ASCENDING),
                PagingConfig(pageSize = 20),
            )
        var exception: Throwable? = null
        try {
            result.pagingData.asSnapshot()
        } catch (e: Throwable) {
            exception = e
        }

        assertThat(exception).isNotNull()
        assertThat(exception!!.message).isEqualTo("Simulated Error")
    }
}
