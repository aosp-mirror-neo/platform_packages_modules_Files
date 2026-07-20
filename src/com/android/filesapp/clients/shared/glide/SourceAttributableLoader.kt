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

import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.VectorDrawable
import com.bumptech.glide.Priority
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.data.DataFetcher
import com.bumptech.glide.load.model.ModelLoader
import com.bumptech.glide.load.model.ModelLoaderFactory
import com.bumptech.glide.load.model.MultiModelLoaderFactory
import com.bumptech.glide.signature.ObjectKey
import kotlinx.coroutines.runBlocking

/**
 * Resolves a [ThemedIconModel] capability into a [Drawable] safely applying dynamic tinting logic.
 */
class SourceAttributableLoader : ModelLoader<ThemedIconModel, Drawable> {

    override fun buildLoadData(model: ThemedIconModel, w: Int, h: Int, o: Options) =
        ModelLoader.LoadData(ObjectKey(model), Fetcher(model))

    override fun handles(model: ThemedIconModel) = true

    private class Fetcher(private val model: ThemedIconModel) : DataFetcher<Drawable> {

        override fun loadData(p: Priority, callback: DataFetcher.DataCallback<in Drawable>) {
            // Glide invokes `loadData` on its asynchronous thread pools.
            runBlocking {
                model.capability
                    .getIcon()
                    .fold(
                        onSuccess = { constantState ->
                            val drawable = constantState.newDrawable()
                            callback.onDataReady(applyThemedIconLogic(drawable, model.tintColor))
                        },
                        onFailure = { error ->
                            callback.onLoadFailed(error as? Exception ?: Exception(error))
                        },
                    )
            }
        }

        private fun applyThemedIconLogic(drawable: Drawable, tintColor: Int?): Drawable {
            if (tintColor == null) return drawable

            when (drawable) {
                is AdaptiveIconDrawable -> {
                    if (drawable.background != null && drawable.foreground == null) {
                        drawable.background.mutate().setTint(tintColor)
                    }
                }
                is VectorDrawable -> {
                    drawable.mutate().setTint(tintColor)
                }
            }
            return drawable
        }

        override fun cleanup() {}

        override fun cancel() {}

        override fun getDataClass() = Drawable::class.java

        override fun getDataSource() = DataSource.LOCAL
    }

    class Factory : ModelLoaderFactory<ThemedIconModel, Drawable> {
        override fun build(multiFactory: MultiModelLoaderFactory) = SourceAttributableLoader()

        override fun teardown() {}
    }
}
