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

import android.provider.DocumentsContract.Document
import android.webkit.MimeTypeMap
import java.util.Locale

/**
 * Represents a parsed filename split into its base name and optional file extension.
 *
 * @property name The base name of the file.
 * @property extension The extension of the file without the leading dot, or null if absent.
 */
data class SplitFileName(val name: String, val extension: String?)

/**
 * Utility object for manipulating and validating file names, particularly enforcing FAT/exFAT
 * filename compatibility restrictions.
 *
 * This object contains pure string manipulation and validation routines. It is separated from I/O
 * handlers to maintain the Single Responsibility Principle, ensuring that file system formatting
 * rules can be tested and applied independently of physical disk access.
 */
object LdpFilenameUtils {

    private const val MIN_ASCII_CONTROL_CHAR = 0x00
    private const val MAX_ASCII_CONTROL_CHAR = 0x1f
    private const val MIME_TYPE_OCTET_STREAM = "application/octet-stream"
    private const val ELLIPSIS = "..."
    private const val MIN_TRIM_BYTES = 3

    /** Maximum code point that can be represented in 1 byte of UTF-8 (ASCII). */
    private const val MAX_UTF8_1_BYTE_CODEPOINT = 0x7F
    /** Maximum code point that can be represented in 2 bytes of UTF-8. */
    private const val MAX_UTF8_2_BYTE_CODEPOINT = 0x7FF
    /**
     * Maximum code point that can be represented in 3 bytes of UTF-8 (Basic Multilingual Plane).
     */
    private const val MAX_UTF8_3_BYTE_CODEPOINT = 0xFFFF

    /**
     * Calculates the exact UTF-8 byte length of a Unicode code point without object allocation.
     * Matches the core Android string serialization logic (e.g., in libcore/android.os.Parcel).
     */
    private fun getUtf8ByteCount(codePoint: Int): Int {
        return when {
            codePoint <= MAX_UTF8_1_BYTE_CODEPOINT -> 1
            codePoint <= MAX_UTF8_2_BYTE_CODEPOINT -> 2
            codePoint <= MAX_UTF8_3_BYTE_CODEPOINT -> 3
            else -> 4
        }
    }

    fun isValidFatFilenameCodePoint(codePoint: Int): Boolean {
        if (codePoint in MIN_ASCII_CONTROL_CHAR..MAX_ASCII_CONTROL_CHAR) return false
        return when (codePoint) {
            '"'.code,
            '*'.code,
            '/'.code,
            ':'.code,
            '<'.code,
            '>'.code,
            '?'.code,
            '\\'.code,
            '|'.code,
            0x7F -> false
            else -> true
        }
    }

    fun buildValidFatFilename(name: String): String {
        // Strip trailing spaces and dots which are invalid on FAT filesystems and Windows.
        val trimmed = name.trimEnd(' ', '.')
        if (trimmed.isEmpty()) {
            return "(invalid)"
        }

        return replaceInvalidFatChars(trimmed)
    }

    /**
     * Replaces invalid FAT characters with underscores. Iterating by code points preserves 32-bit
     * surrogate pairs (like emojis) intact, whereas iterating by 16-bit char can corrupt them by
     * splitting them in half.
     */
    private fun replaceInvalidFatChars(name: String): String {
        val builder = StringBuilder()
        var i = 0
        while (i < name.length) {
            val codePoint = name.codePointAt(i)
            val charCount = Character.charCount(codePoint)

            val validCodePoint = if (isValidFatFilenameCodePoint(codePoint)) codePoint else '_'.code
            builder.appendCodePoint(validCodePoint)
            i += charCount
        }
        return builder.toString()
    }

    /**
     * Trims a filename to fit within a specific byte limit [maxBytes], avoiding surrogate pair
     * corruption.
     *
     * Keeps characters from both the head and tail of the string and inserts "..." in the middle.
     * Complexity is O(maxBytes) time and memory, preventing ANRs on arbitrarily long inputs.
     */
    fun trimFilename(res: StringBuilder, maxBytes: Int) {
        require(maxBytes >= MIN_TRIM_BYTES) { "maxBytes must be at least $MIN_TRIM_BYTES" }
        val rawString = res.toString()
        val rawStringLength = rawString.length

        // Fast-path: if length > maxBytes, it definitely exceeds maxBytes in UTF-8 (1 char >= 1
        // byte).
        // Otherwise, precisely calculate UTF-8 bytes to avoid O(N) allocation on massive strings.
        if (rawStringLength <= maxBytes) {
            val totalBytes = rawString.toByteArray(Charsets.UTF_8).size
            if (totalBytes <= maxBytes) return
        }

        val budget = maxBytes - MIN_TRIM_BYTES
        val prefixBudget = budget / 2
        var prefixBytes = 0
        var prefixEnd = 0
        while (prefixEnd < rawStringLength) {
            val codePoint = rawString.codePointAt(prefixEnd)
            val charCount = Character.charCount(codePoint)
            val cpBytes = getUtf8ByteCount(codePoint)
            if (prefixBytes + cpBytes > prefixBudget) break
            prefixBytes += cpBytes
            prefixEnd += charCount
        }

        val suffixBudget = budget - prefixBytes
        var suffixBytes = 0
        var suffixStart = rawStringLength
        while (suffixStart > prefixEnd) {
            val codePoint = rawString.codePointBefore(suffixStart)
            val charCount = Character.charCount(codePoint)
            val cpBytes = getUtf8ByteCount(codePoint)
            if (suffixBytes + cpBytes > suffixBudget) break
            suffixBytes += cpBytes
            suffixStart -= charCount
        }

        val prefix = rawString.substring(0, prefixEnd)
        val suffix = rawString.substring(suffixStart)

        res.setLength(0)
        res.append(prefix).append(ELLIPSIS).append(suffix)
    }

    fun splitFileName(mimeType: String, displayName: String): SplitFileName {
        var name: String
        var ext: String?

        if (Document.MIME_TYPE_DIR == mimeType) {
            name = displayName
            ext = null
        } else {
            var mimeTypeFromExt: String?
            val lastDot = displayName.lastIndexOf('.')
            if (lastDot > 0) {
                name = displayName.substring(0, lastDot)
                ext = displayName.substring(lastDot + 1)
                mimeTypeFromExt =
                    MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase(Locale.ROOT))
            } else {
                name = displayName
                ext = null
                mimeTypeFromExt = null
            }
            if (mimeTypeFromExt == null) {
                mimeTypeFromExt = MIME_TYPE_OCTET_STREAM
            }
            val extFromMimeType =
                if (MIME_TYPE_OCTET_STREAM == mimeType) {
                    null
                } else {
                    MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                }
            if (mimeType != mimeTypeFromExt && ext != extFromMimeType) {
                // No match; insist that create file matches requested MIME
                // Prefer creating the file with the matching MIME type extension
                // rather than returning a mismatched file that might get "lost" to the user as a
                // different type.
                name = displayName
                ext = extFromMimeType
            }
        }
        return SplitFileName(name, ext)
    }
}
