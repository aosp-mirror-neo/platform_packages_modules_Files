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
import android.os.ParcelFileDescriptor
import com.android.filesapp.shared.File
import com.android.filesapp.shared.MimeType
import com.bumptech.glide.Glide
import com.bumptech.glide.Registry
import com.bumptech.glide.annotation.GlideModule
import com.bumptech.glide.module.AppGlideModule
import com.bumptech.glide.module.GlideModule as ManifestGlideModule

/** Register custom Glide model loaders with Glide to enable system icon and file resolution. */
@GlideModule
class FilesAppGlideModule : AppGlideModule(), ManifestGlideModule {
    override fun registerComponents(context: Context, glide: Glide, registry: Registry) {
        registry.prepend(
            MimeType::class.java,
            Drawable::class.java,
            MimeTypeLoader.Factory(context),
        )
        registry.prepend(
            ThemedIconModel::class.java,
            Drawable::class.java,
            SourceAttributableLoader.Factory(),
        )
        registry.prepend(
            File::class.java,
            ParcelFileDescriptor::class.java,
            OpenableFileLoader.Factory(),
        )
    }
}
