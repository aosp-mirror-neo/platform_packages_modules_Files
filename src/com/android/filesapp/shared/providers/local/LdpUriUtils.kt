/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.filesapp.shared.providers.local

import android.icu.lang.UCharacter
import android.icu.lang.UProperty
import android.net.Uri
import android.util.Log

/**
 * A decoded structural representation of a LocalDocumentsProvider (LDP) Document ID string.
 *
 * @param volumeId The parsed storage volume identifier (e.g., "primary" or a UUID).
 * @param relativePath The fully URL-decoded relative path distance to the physical file.
 * @param isLocationRedacted True if the `.r` privacy modifier is present in the document prefix.
 */
data class ParsedLdpId(
    val volumeId: String,
    val relativePath: String,
    val isLocationRedacted: Boolean,
)

/**
 * Utility functions for structural string manipulation of LocalDocumentsProvider (LDP) Document
 * IDs.
 *
 * Provides stateless helpers for extracting the volume ID, decoding relative paths, detecting the
 * `.r` location privacy modifier, and safely formatting system IDs.
 */
object LdpUriUtils {

    private const val DIR_ANDROID_DATA = "android/data"
    private const val DIR_ANDROID_OBB = "android/obb"
    private const val DIR_ANDROID_SANDBOX = "android/sandbox"

    private const val TAG = "LdpUriUtils"
    private const val PREFIX_PATH = "path"
    private const val PREFIX_PATH_REDACTED = "path.r"
    private const val DELIMITER = ":"

    /**
     * Parses the provided string-based document ID into a structural [ParsedLdpId].
     *
     * Example: `path.r:primary:DCIM/photo.jpg` or `path:ABCD-1234:Download/file.pdf`
     */
    fun parse(documentId: String): ParsedLdpId? {
        val parts = documentId.split(DELIMITER, limit = 3)
        if (parts.size != 3) return null

        val prefix = parts[0]
        val volumeId = parts[1]
        if (volumeId.isEmpty()) return null

        val relativePathEncoded = parts[2]
        val isLocationRedacted =
            when (prefix) {
                PREFIX_PATH -> false
                PREFIX_PATH_REDACTED -> true
                else -> return null
            }

        val relativePath =
            try {
                filterDefaultIgnorableCodepoints(Uri.decode(relativePathEncoded))
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "Failed to decode relative path: $relativePathEncoded", e)
                return null
            }

        return ParsedLdpId(volumeId, relativePath, isLocationRedacted)
    }

    /**
     * Constructs a string-based document ID from a string path and string volume. Appends the `.r`
     * privacy modifier if location redaction is requested.
     */
    fun buildDocumentId(
        volumeId: String,
        relativePath: String,
        isLocationRedacted: Boolean = false,
    ): String? {
        if (volumeId.isEmpty() || volumeId.contains(DELIMITER)) return null

        val prefix = if (isLocationRedacted) PREFIX_PATH_REDACTED else PREFIX_PATH
        return "$prefix$DELIMITER$volumeId$DELIMITER${Uri.encode(relativePath.trimEnd('/'), "/")}"
    }

    /**
     * Normalizes a literal path string and strips out default ignorable code points (e.g. ZWCs).
     *
     * In Android ext4 mount configurations, zero-width characters are silently dropped at the
     * kernel level. If not explicitly filtered prior to Kotlin-level string sandbox checks, this
     * creates a Canonicalization Mismatch vulnerability (e.g., CVE-2024-43093), allowing restricted
     * access bypass.
     */
    private fun filterDefaultIgnorableCodepoints(path: String): String {
        if (path.isEmpty()) return path

        val len = path.length
        var i = 0
        var builder: StringBuilder? = null

        while (i < len) {
            val codePoint = path.codePointAt(i)
            if (UCharacter.hasBinaryProperty(codePoint, UProperty.DEFAULT_IGNORABLE_CODE_POINT)) {
                if (builder == null) {
                    builder = StringBuilder(len)
                    builder.append(path.substring(0, i))
                }
            } else {
                builder?.appendCodePoint(codePoint)
            }
            i += Character.charCount(codePoint)
        }
        return builder?.toString() ?: path
    }

    /**
     * Identifies natively restricted sandbox boundaries in Android spanning scoped-storage
     * application paths (data, obb, sandbox).
     */
    fun isRestrictedScopedStoragePath(path: String): Boolean {
        val sanitizedPath = filterDefaultIgnorableCodepoints(path)
        return sanitizedPath.equals(DIR_ANDROID_DATA, ignoreCase = true) ||
            sanitizedPath.startsWith("$DIR_ANDROID_DATA/", ignoreCase = true) ||
            sanitizedPath.equals(DIR_ANDROID_OBB, ignoreCase = true) ||
            sanitizedPath.startsWith("$DIR_ANDROID_OBB/", ignoreCase = true) ||
            sanitizedPath.equals(DIR_ANDROID_SANDBOX, ignoreCase = true) ||
            sanitizedPath.startsWith("$DIR_ANDROID_SANDBOX/", ignoreCase = true)
    }
}
