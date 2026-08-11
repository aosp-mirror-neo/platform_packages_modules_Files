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
package com.android.filesapp.services.local.documents

import android.provider.DocumentsContract
import com.android.filesapp.shared.MimeType

/**
 * Type-safe wrapper for a DocumentsProvider document ID or a root ID. Unique within the scope of a
 * single provider.
 */
sealed interface EntryId {
    /** @see [android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID] */
    @JvmInline value class Document(val value: String) : EntryId

    /** @see [android.provider.DocumentsContract.Root.COLUMN_ROOT_ID] */
    @JvmInline value class Root(val value: String) : EntryId
}

/**
 * Represents a DocumentsProvider root.
 *
 * @see [android.provider.DocumentsContract.Root]
 */
data class DocumentsRoot(
    /**
     * Unique identifier of the authority this root belongs to, e.g. "org.example.app.provider". Not
     * the same as the app's package name.
     */
    val authority: String,
    /**
     * Root identifier that is unique within the scope of the authority. It should be treated as an
     * opaque token and not be interpreted. It is NOT the same as [documentId], and its values form
     * a separate namespace.
     *
     * @see [android.provider.DocumentsContract.Root.COLUMN_ROOT_ID]
     */
    val rootId: EntryId.Root,
    /**
     * ID of the document that this root is represented by. Unique within the scope of the
     * authority. It is NOT the same as [rootId], and its values form a separate namespace.
     *
     * @see [android.provider.DocumentsContract.Root.COLUMN_DOCUMENT_ID]
     */
    val documentId: EntryId.Document,
    /**
     * User-visible display name of the root.
     *
     * @see [android.provider.DocumentsContract.Root.COLUMN_TITLE]
     */
    val displayName: String,
    /**
     * The total capacity of the root in bytes. Null if unknown.
     *
     * @see [android.provider.DocumentsContract.Root.COLUMN_CAPACITY_BYTES]
     */
    val capacityBytes: Long?,
    /**
     * The number of available bytes in the root. Null if unknown.
     *
     * @see [android.provider.DocumentsContract.Root.COLUMN_AVAILABLE_BYTES]
     */
    val availableBytes: Long?,
    /**
     * Flags that apply to the root.
     *
     * @see [android.provider.DocumentsContract.Root.COLUMN_FLAGS]
     */
    val flags: RootFlags,
)

/**
 * Represents a DocumentsProvider document.
 *
 * @see [android.provider.DocumentsContract.Document]
 */
data class Document(
    /**
     * Unique identifier of the authority this document belongs to, e.g. "org.example.app.provider".
     * Not the same as the app's package name.
     */
    val authority: String,
    /**
     * Unique identifier of the document.
     *
     * @see [android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID]
     */
    val id: EntryId.Document,
    /**
     * User-visible display name of the document.
     *
     * @see [android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME]
     */
    val displayName: String,
    /**
     * The size of the document in bytes. Null if unknown.
     *
     * @see [android.provider.DocumentsContract.Document.COLUMN_SIZE]
     */
    val size: Long?,
    /**
     * The timestamp when the document was last modified, in milliseconds since Epoch. Null if
     * unknown.
     *
     * @see [android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED]
     */
    val lastModifiedMs: Long?,
    /**
     * The MIME type of the document. Null if unknown.
     *
     * @see [android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE]
     */
    val mimeType: MimeType,
    /**
     * Flags that apply to the document.
     *
     * @see [android.provider.DocumentsContract.Document.COLUMN_FLAGS]
     */
    val flags: DocumentFlags,
)

/**
 * Wrapper for document flags.
 *
 * Unused flags:
 * - [android.provider.DocumentsContract.Document.FLAG_DIR_PREFERS_GRID]
 * - [android.provider.DocumentsContract.Document.FLAG_DIR_PREFERS_LAST_MODIFIED]
 * - [android.provider.DocumentsContract.Document.FLAG_WEB_LINKABLE]
 *
 * @see [android.provider.DocumentsContract.Document.COLUMN_FLAGS]
 */
@JvmInline
value class DocumentFlags(val raw: Int) {
    val supportsWrite: Boolean
        get() = (raw and DocumentsContract.Document.FLAG_SUPPORTS_WRITE) != 0

    val supportsDelete: Boolean
        get() = (raw and DocumentsContract.Document.FLAG_SUPPORTS_DELETE) != 0

    val supportsThumbnail: Boolean
        get() = (raw and DocumentsContract.Document.FLAG_SUPPORTS_THUMBNAIL) != 0

    val dirSupportsCreate: Boolean
        get() = (raw and DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) != 0

    val supportsRename: Boolean
        get() = (raw and DocumentsContract.Document.FLAG_SUPPORTS_RENAME) != 0

    val supportsCopy: Boolean
        get() = (raw and DocumentsContract.Document.FLAG_SUPPORTS_COPY) != 0

    val supportsMove: Boolean
        get() = (raw and DocumentsContract.Document.FLAG_SUPPORTS_MOVE) != 0

    val supportsRemove: Boolean
        get() = (raw and DocumentsContract.Document.FLAG_SUPPORTS_REMOVE) != 0

    val supportsSettings: Boolean
        get() = (raw and DocumentsContract.Document.FLAG_SUPPORTS_SETTINGS) != 0

    val isPartial: Boolean
        get() = (raw and DocumentsContract.Document.FLAG_PARTIAL) != 0

    val hasMetadata: Boolean
        get() = (raw and DocumentsContract.Document.FLAG_SUPPORTS_METADATA) != 0

    val supportsSubtreeSearch: Boolean
        get() = (raw and DocumentsContract.Document.FLAG_SUPPORTS_SUBTREE_SEARCH) != 0
}

/**
 * Wrapper for root flags.
 *
 * Unused flags (removable storage is not handled by DocumentsProvider anymore):
 * - [android.provider.DocumentsContract.Root.FLAG_REMOVABLE_SD]
 * - [android.provider.DocumentsContract.Root.FLAG_REMOVABLE_USB]
 *
 * @see [android.provider.DocumentsContract.Root.COLUMN_FLAGS]
 */
@JvmInline
value class RootFlags(val raw: Int) {
    val supportsCreate: Boolean
        get() = (raw and DocumentsContract.Root.FLAG_SUPPORTS_CREATE) != 0

    val isLocalOnly: Boolean
        get() = (raw and DocumentsContract.Root.FLAG_LOCAL_ONLY) != 0

    val supportsRecents: Boolean
        get() = (raw and DocumentsContract.Root.FLAG_SUPPORTS_RECENTS) != 0

    val supportsSearch: Boolean
        get() = (raw and DocumentsContract.Root.FLAG_SUPPORTS_SEARCH) != 0

    val supportsIsChild: Boolean
        get() = (raw and DocumentsContract.Root.FLAG_SUPPORTS_IS_CHILD) != 0

    val supportsEject: Boolean
        get() = (raw and DocumentsContract.Root.FLAG_SUPPORTS_EJECT) != 0

    val isEmpty: Boolean
        get() = (raw and DocumentsContract.Root.FLAG_EMPTY) != 0

    val hasSettings: Boolean
        get() = (raw and DocumentsContract.Root.FLAG_HAS_SETTINGS) != 0

    val supportsQueryTrash: Boolean
        get() = (raw and DocumentsContract.Root.FLAG_SUPPORTS_QUERY_TRASH) != 0

    val isLimitedFunctionalityWhenOffline: Boolean
        get() = (raw and DocumentsContract.Root.FLAG_LIMITED_FUNCTIONALITY_WHEN_OFFLINE) != 0

    val isAdvanced: Boolean
        get() = (raw and DocumentsContract.Root.FLAG_ADVANCED) != 0
}
