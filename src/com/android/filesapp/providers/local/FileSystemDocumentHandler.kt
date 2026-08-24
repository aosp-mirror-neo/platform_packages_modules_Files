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

package com.android.filesapp.providers.local

import android.util.Log
import com.android.filesapp.shared.providers.local.LdpFilenameUtils
import java.io.File
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Core execution layer responsible for performing direct file system I/O operations.
 *
 * This handler decouples `java.nio` operational semantics from the Android-specific
 * `DocumentsProvider` abstractions. It handles low-level tasks such as file stream generation,
 * creating custom data pipes for dynamic EXIF location redaction, file generation, and physical
 * file tree traversal.
 *
 * Note: Path parameters passed to this class are assumed to be securely verified. Architectural
 * boundaries dictate that callers (like `LocalDocumentsProvider`) MUST resolve exact volume roots
 * and defensively trap path traversals before invoking this executor.
 */
// TODO(b/535541061): Implement file system query semantics.
open class FileSystemDocumentHandler(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {

    companion object {
        private const val TAG = "FileSystemDocumentHandler"
        private const val MAX_FILENAME_BYTES = 255
        private const val MIN_NAME_BYTES = 3
        private const val MAX_UNIQUE_SUFFIX_ATTEMPTS = 32
    }

    /**
     * Atomically creates a unique file, appending incremented numerical suffixes if collisions
     * occur.
     *
     * Offloaded to [ioDispatcher] to prevent blocking Binder threads.
     *
     * Ensures critical OS errors like EACCES (Permission Denied) or ENOSPC (Disk Full) propagate
     * immediately rather than being masked as a name collision.
     *
     * @throws IOException if a unique file cannot be created after [MAX_UNIQUE_SUFFIX_ATTEMPTS].
     */
    open suspend fun createUniqueFile(parent: File, mimeType: String, displayName: String): File =
        withContext(ioDispatcher) {
            val split = LdpFilenameUtils.splitFileName(mimeType, displayName)
            val name = LdpFilenameUtils.buildValidFatFilename(split.name)
            val ext =
                split.extension
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { LdpFilenameUtils.buildValidFatFilename(it) }

            var n = 0
            var file = buildFile(parent, name, ext)
            while (true) {
                try {
                    Files.createFile(file.toPath())
                    break
                } catch (e: FileAlreadyExistsException) {
                    if (n++ >= MAX_UNIQUE_SUFFIX_ATTEMPTS) {
                        throw IOException(
                            "Failed to create unique file after $MAX_UNIQUE_SUFFIX_ATTEMPTS attempts",
                            e,
                        )
                    }
                    file = buildFile(parent, name, ext, " ($n)")
                }
            }
            file
        }

    /**
     * Atomically creates a unique directory, appending incremented numerical suffixes if collisions
     * occur.
     *
     * Offloaded to [ioDispatcher] to prevent blocking Binder threads.
     *
     * Ensures critical OS errors like EACCES (Permission Denied) or ENOSPC (Disk Full) propagate
     * immediately rather than being masked as a name collision.
     *
     * @throws IOException if a unique directory cannot be created after
     *   [MAX_UNIQUE_SUFFIX_ATTEMPTS].
     */
    open suspend fun createUniqueDirectory(parent: File, displayName: String): File =
        withContext(ioDispatcher) {
            val name = LdpFilenameUtils.buildValidFatFilename(displayName)
            var n = 0
            var file = buildFile(parent, name, null)
            while (true) {
                try {
                    Files.createDirectory(file.toPath())
                    break
                } catch (e: FileAlreadyExistsException) {
                    if (n++ >= MAX_UNIQUE_SUFFIX_ATTEMPTS) {
                        throw IOException(
                            "Failed to create unique directory after $MAX_UNIQUE_SUFFIX_ATTEMPTS attempts",
                            e,
                        )
                    }
                    file = buildFile(parent, name, null, " ($n)")
                }
            }
            file
        }

    private fun buildFile(parent: File, name: String, ext: String?, suffix: String = ""): File {
        var extPart = if (ext.isNullOrEmpty()) "" else ".$ext"
        val suffixBytes = suffix.toByteArray(Charsets.UTF_8).size

        // Even though vfat allows 255 UCS-2 chars, we might eventually write to
        // ext4 through a FUSE layer, so use that limit.
        var extBytes = extPart.toByteArray(Charsets.UTF_8)
        val requiredBaseBytes = MIN_NAME_BYTES + suffixBytes
        if (extBytes.size > MAX_FILENAME_BYTES - requiredBaseBytes) {
            val msg =
                "Extension too long: ${extBytes.size} bytes. Max allowed is ${MAX_FILENAME_BYTES - requiredBaseBytes}."
            Log.e(TAG, msg)
            throw IllegalArgumentException(msg)
        }

        val maxNameBytes = MAX_FILENAME_BYTES - extBytes.size - suffixBytes
        val builder = StringBuilder(name)
        LdpFilenameUtils.trimFilename(builder, maxNameBytes)
        return File(parent, builder.toString() + suffix + extPart)
    }
}
