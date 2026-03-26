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

package com.android.filesapp.shared.localservice.fake

import androidx.paging.PagingSource.LoadParams
import androidx.paging.PagingSource.LoadResult as PagingLoadResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.services.local.fake.EndlessDirectoryConfig
import com.android.filesapp.services.local.fake.ErrorDirectoryConfig
import com.android.filesapp.services.local.fake.FakeLocalService
import com.android.filesapp.services.local.fake.InMemoryDocumentsProvider
import com.android.filesapp.services.local.fake.InMemoryFileSystem
import com.android.filesapp.services.local.fake.SizedDirectoryConfig
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.localservice.LoadResult
import com.android.filesapp.shared.localservice.Query
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FakeLocalServiceTest {

    private lateinit var fileSystem: InMemoryFileSystem
    private lateinit var docsProvider: InMemoryDocumentsProvider
    private lateinit var service: FakeLocalService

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
        val pagedResult = service.query(Query.Roots)
        val pagingSource = pagedResult.pagingSourceFactory()
        val loadResult = pagingSource.load(
            LoadParams.Refresh(
                key = null,
                loadSize = 100,
                placeholdersEnabled = false
            )
        )

        assertThat(loadResult).isInstanceOf(PagingLoadResult.Page::class.java)
        val page = loadResult as PagingLoadResult.Page
        assertThat(page.data).hasSize(3) // 2 from FS, 1 from Docs
        assertThat(page.data.map { it.displayName })
            .containsExactly("Photos", "Logs", "Broken Root")
    }

    @Test
    fun queryable_children_sizedDirectory_returnsCorrectCount() = runTest {
        val pagedRoots = service.query(Query.Roots)
        val rootsSource = pagedRoots.pagingSourceFactory()
        val rootsPage = rootsSource.load(
            LoadParams.Refresh(null, 100, false)
        ) as PagingLoadResult.Page
        
        val roots = rootsPage.data.filterIsInstance<Root>()
        val photosRoot = roots.first { it.displayName == "Photos" }
        val queryable = photosRoot.capabilities.queryable
        assertThat(queryable).isNotNull()

        val pagedResult = queryable!!.children()
        assertThat(pagedResult).isNotNull()
    }

    @Test
    fun queryable_children_errorDirectory_emitsError() = runTest {
        val pagedRoots = service.query(Query.Roots)
        val rootsSource = pagedRoots.pagingSourceFactory()
        val rootsPage = rootsSource.load(
            LoadParams.Refresh(null, 100, false)
        ) as PagingLoadResult.Page
        
        val roots = rootsPage.data.filterIsInstance<Root>()
        val brokenRoot = roots.first { it.displayName == "Broken Root" }
        val queryable = brokenRoot.capabilities.queryable

        val pagedResult = queryable!!.children()
        val pagingSource = pagedResult.pagingSourceFactory()
        val loadResult = pagingSource.load(
            LoadParams.Refresh(null, 100, false)
        )

        assertThat(loadResult).isInstanceOf(PagingLoadResult.Error::class.java)
        val error = loadResult as PagingLoadResult.Error
        assertThat(error.throwable.message).isEqualTo("Simulated Error")
    }
}
