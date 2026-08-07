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

package com.android.filesapp.clients.shared.glide

import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.File
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.Openable
import com.bumptech.glide.Priority
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.data.DataFetcher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class OpenableFileLoaderTest {

    private val callback = mock<DataFetcher.DataCallback<in ParcelFileDescriptor>>()
    private val options = Options()

    // Helper to mock a File with specific openable capability
    private fun createFile(openable: Openable?): File {
        val capabilities = mock<ItemCapabilities> {
            on { this.openable } doReturn openable
        }
        return mock {
            on { this.capabilities } doReturn capabilities
        }
    }

    @Test
    fun handles_withOpenable_returnsTrue() {
        val file = createFile(mock<Openable>())
        val loader = OpenableFileLoader()
        assertTrue(loader.handles(file))
    }

    @Test
    fun handles_withoutOpenable_returnsFalse() {
        val file = createFile(null)
        val loader = OpenableFileLoader()
        assertFalse(loader.handles(file))
    }

    @Test
    fun buildLoadData_withoutOpenable_returnsNull() {
        val file = createFile(null)
        val loader = OpenableFileLoader()
        assertNull(loader.buildLoadData(file, 100, 100, options))
    }

    @Test
    fun loadData_success_callsDataReady() {
        val pfd = mock<ParcelFileDescriptor>()
        val mockOpenable = mock<Openable> {
            onBlocking { open() } doReturn Result.success(pfd)
        }
        val file = createFile(mockOpenable)
        val loader = OpenableFileLoader()
        val loadData = requireNotNull(loader.buildLoadData(file, 100, 100, options))

        loadData.fetcher.loadData(Priority.NORMAL, callback)

        verify(callback).onDataReady(pfd)
        verify(callback, never()).onLoadFailed(any())
    }

    @Test
    fun loadData_failure_callsLoadFailed() {
        val exception = Exception("Failed to open PFD")
        val mockOpenable = mock<Openable> {
            onBlocking { open() } doReturn Result.failure(exception)
        }
        val file = createFile(mockOpenable)
        val loader = OpenableFileLoader()
        val loadData = requireNotNull(loader.buildLoadData(file, 100, 100, options))

        loadData.fetcher.loadData(Priority.NORMAL, callback)

        verify(callback).onLoadFailed(exception)
        verify(callback, never()).onDataReady(any())
    }

    @Test
    fun cleanup_closesPfd() {
        val pfd = mock<ParcelFileDescriptor>()
        val mockOpenable = mock<Openable> {
            onBlocking { open() } doReturn Result.success(pfd)
        }
        val file = createFile(mockOpenable)
        val loader = OpenableFileLoader()
        val loadData = requireNotNull(loader.buildLoadData(file, 100, 100, options))

        // Trigger data load to populate the fetcher's internal PFD reference
        loadData.fetcher.loadData(Priority.NORMAL, callback)

        // Cleanup should close the file descriptor to prevent leaks
        loadData.fetcher.cleanup()

        verify(pfd).close()
    }
}
