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

import android.content.Context
import android.graphics.drawable.Drawable
import com.android.filesapp.shared.MimeType
import com.bumptech.glide.Priority
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.data.DataFetcher
import com.bumptech.glide.load.model.ModelLoader
import com.bumptech.glide.load.model.ModelLoaderFactory
import com.bumptech.glide.load.model.MultiModelLoaderFactory
import com.bumptech.glide.signature.ObjectKey

/**
 * Resolves a [MimeType] into a [Drawable] by querying the system [ContentResolver]. This ensures we
 * use the authoritative, system-defined icons for various file types.
 */
internal class MimeTypeLoader(private val context: Context) : ModelLoader<MimeType, Drawable> {

    override fun buildLoadData(model: MimeType, w: Int, h: Int, o: Options) =
        ModelLoader.LoadData(ObjectKey(model), Fetcher(context, model))

    override fun handles(model: MimeType) = true

    private class Fetcher(private val context: Context, private val model: MimeType) :
        DataFetcher<Drawable> {
        override fun loadData(p: Priority, callback: DataFetcher.DataCallback<in Drawable>) {
            try {
                // ContentResolver.getTypeInfo provides access to the global registry of mime types
                // and their associated system icons.
                val typeValue =
                    when (model) {
                        is MimeType.File.Type -> model.value
                        is MimeType.Dir -> model.value
                        is MimeType.File.Unknown -> "application/octet-stream"
                    }
                val typeInfo = context.contentResolver.getTypeInfo(typeValue)
                callback.onDataReady(typeInfo.icon.loadDrawable(context))
            } catch (e: Exception) {
                callback.onLoadFailed(e)
            }
        }

        // MimeType icons are locally resolved from the ContentResolver and don't involve
        // transient resources like streams or bitmaps that require explicit cleanup.
        override fun cleanup() {}

        // MimeType resolution is synchronous and nearly instantaneous; there is no
        // meaningful way to cancel the ContentResolver query once it's started.
        override fun cancel() {}

        override fun getDataClass() = Drawable::class.java

        override fun getDataSource() = DataSource.LOCAL
    }

    /** Factory for creating [MimeTypeLoader] instances. */
    class Factory(private val context: Context) : ModelLoaderFactory<MimeType, Drawable> {
        override fun build(multiFactory: MultiModelLoaderFactory) = MimeTypeLoader(context)

        override fun teardown() {}
    }
}
