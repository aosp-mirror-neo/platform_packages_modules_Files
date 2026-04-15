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

package com.android.filesapp.clients.shared.composables.adaptablefilelist

import android.provider.DocumentsContract.Document.MIME_TYPE_DIR
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item

/**
 * The display mime type for the [Item].
 *
 * This maps the [Item] to its specific implementation ([File] or [Directory]) to resolve the mime
 * type for UI display purposes.
 */
val Item.displayMimeType: String?
    get() =
        when (this) {
            is File -> mimeType
            is Directory -> MIME_TYPE_DIR
            else -> null
        }

/**
 * The display size in bytes for the [Item].
 *
 * This maps the [Item] to its specific implementation (e.g., [File]) to resolve the size for UI
 * display purposes.
 */
val Item.displaySizeBytes: Long?
    get() =
        when (this) {
            is File -> size
            else -> null
        }
