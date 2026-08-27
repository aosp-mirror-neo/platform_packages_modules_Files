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

package com.android.filesapp.clients.shared.composables.fileview

import com.android.filesapp.shared.Container
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.matchesAny

/**
 * The display mime type for the [Item].
 *
 * This maps the [Item] to its specific implementation ([File] or [Directory]) to resolve the mime
 * type for UI display purposes.
 */
val Item.displayMimeType: MimeType
    get() =
        when (this) {
            is File -> mimeType
            is Directory -> MimeType.Dir
            else -> MimeType.File.Unknown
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

/**
 * Determines whether an [Item] is enabled given a set of allowed [mimeTypes].
 *
 * Containers (e.g. [Directory] and [Root]) are always enabled to allow folder navigation. [File]s
 * are enabled if their [File.mimeType] matches any of the [mimeTypes], or if [mimeTypes] is empty.
 */
fun Item.isItemEnabledForMimeTypes(mimeTypes: Set<String>): Boolean =
    if (mimeTypes.isEmpty()) {
        true
    } else {
        when (this) {
            is Container -> true
            is File -> mimeType.matchesAny(mimeTypes)
        }
    }
