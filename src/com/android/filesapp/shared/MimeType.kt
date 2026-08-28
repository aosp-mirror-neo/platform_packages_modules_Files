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

package com.android.filesapp.shared

import android.provider.DocumentsContract
import java.util.Locale

/** A strong type representing a MIME type. */
sealed class MimeType {
    abstract val value: String?

    object Dir : MimeType() {
        override val value: String
            get() = DocumentsContract.Document.MIME_TYPE_DIR

        override fun toString() = "MIME($value)"

        override fun hashCode(): Int = 1
    }

    sealed class File : MimeType() {
        data class Type(val major: String, val minor: String) : File() {
            override fun toString() = "MIME($value)"

            override val value: String
                get() = "$major/$minor"
        }

        object Unknown : File() {
            override val value: String?
                get() = null

            override fun toString() = "MIME(unknown)"

            override fun hashCode(): Int = 0
        }

        companion object {
            operator fun invoke(value: String?): File {
                if (value.isNullOrBlank()) return Unknown
                val parts = value.lowercase(Locale.ROOT).split("/", limit = 2)
                if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return Unknown
                return Type(parts[0], parts[1])
            }
        }
    }

    companion object {
        operator fun invoke(value: String?): MimeType = if (isDir(value)) Dir else File(value)

        fun isDir(value: String?): Boolean = value == Dir.value
    }
}

/** Returns true if this [MimeType] represents an image. */
fun MimeType.isImage(): Boolean = this is MimeType.File.Type && major == "image"

/** Returns true if this [MimeType] represents a video. */
fun MimeType.isVideo(): Boolean = this is MimeType.File.Type && major == "video"

/** Returns true if this [MimeType] represents a PDF document. */
fun MimeType.isPdf(): Boolean = this is MimeType.File.Type && minor == "pdf"

/** Returns true if this [MimeType] represents an audio file. */
fun MimeType.isAudio(): Boolean = this is MimeType.File.Type && major == "audio"

/** Returns true if this [MimeType] matches the given [filter]. */
fun MimeType.matches(filter: String): Boolean {
    val normalized = filter.trim().lowercase(Locale.ROOT)
    if (normalized == "*/*" || normalized == "*") {
        return true
    }
    val parts = normalized.split("/", limit = 2)
    if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
        return false
    }
    val (filterMajor, filterMinor) = parts
    return when (this) {
        is MimeType.Dir -> {
            val dirParts = DocumentsContract.Document.MIME_TYPE_DIR.split("/", limit = 2)
            (filterMajor == "*" || filterMajor == dirParts[0]) &&
                (filterMinor == "*" || filterMinor == dirParts[1])
        }
        is MimeType.File.Type -> {
            (filterMajor == "*" || filterMajor == major) &&
                (filterMinor == "*" || filterMinor == minor)
        }
        is MimeType.File.Unknown -> false
    }
}

/** Returns true if this [MimeType] matches any of the given [filters]. */
fun MimeType.matchesAny(filters: Set<String>): Boolean {
    if (filters.isEmpty()) return true
    return filters.any { matches(it) }
}
