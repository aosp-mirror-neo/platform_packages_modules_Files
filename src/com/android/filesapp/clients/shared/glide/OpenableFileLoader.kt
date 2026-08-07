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
import com.android.filesapp.shared.File
import com.android.filesapp.shared.capability.Openable
import com.bumptech.glide.Priority
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.data.DataFetcher
import com.bumptech.glide.load.model.ModelLoader
import com.bumptech.glide.load.model.ModelLoaderFactory
import com.bumptech.glide.load.model.MultiModelLoaderFactory
import com.bumptech.glide.signature.ObjectKey
import kotlinx.coroutines.runBlocking
import java.io.IOException

/**
 * A custom Glide [ModelLoader] that loads [ParcelFileDescriptor] from a [File]
 * if it supports the [Openable] capability.
 */
class OpenableFileLoader : ModelLoader<File, ParcelFileDescriptor> {

    override fun buildLoadData(
        model: File,
        width: Int,
        height: Int,
        options: Options
    ): ModelLoader.LoadData<ParcelFileDescriptor>? {
        val openable = model.capabilities.openable ?: return null
        // Use File itself as the signature key (invalidates when file is modified).
        return ModelLoader.LoadData(
            ObjectKey(model),
            Fetcher(openable)
        )
    }

    override fun handles(model: File) = model.capabilities.openable != null

    private class Fetcher(private val openable: Openable) : DataFetcher<ParcelFileDescriptor> {
        private var pfd: ParcelFileDescriptor? = null

        override fun loadData(
            priority: Priority,
            callback: DataFetcher.DataCallback<in ParcelFileDescriptor>
        ) {
            try {
                runBlocking {
                    openable.open()
                }.fold(
                    onSuccess = { openedPfd ->
                        pfd = openedPfd
                        callback.onDataReady(openedPfd)
                    },
                    onFailure = { throwable ->
                        callback.onLoadFailed(throwable as? Exception ?: Exception(throwable))
                    }
                )
            } catch (e: Exception) {
                callback.onLoadFailed(e)
            }
        }

        override fun cleanup() {
            // Safely close the descriptor once Glide decoding is done.
            pfd?.let {
                try {
                    it.close()
                } catch (e: IOException) {
                }
                pfd = null
            }
        }

        override fun cancel() {
            // TODO(b/543729234): Use a `CancellationSignal.cancel()` here once we migrate to the appropriate openFileDescriptor method implementation for Openable
        }

        override fun getDataClass() = ParcelFileDescriptor::class.java

        override fun getDataSource() = DataSource.LOCAL
    }

    /** Factory for creating [OpenableFileLoader] instances. */
    class Factory : ModelLoaderFactory<File, ParcelFileDescriptor> {
        override fun build(multiFactory: MultiModelLoaderFactory) = OpenableFileLoader()

        override fun teardown() {}
    }
}
