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

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore

private const val PATH_ROOT = "root"
private const val PATH_TREE = "tree"
private const val PATH_DOCUMENT = "document"

/** A strongly-typed representation of a content [Uri] (`content://...`). */
sealed interface ContentUri {
    val authority: String
    val userId: Int?

    /**
     * The authority component formatted with the user ID prefix if present (e.g.
     * `[<userId>@]<authority>`).
     */
    val fullAuthority: String
        get() = if (userId != null) "$userId@$authority" else authority

    /** Converts this [ContentUri] to an Android [Uri]. */
    fun toUri(): Uri

    /** Represents any content URI that is neither a [DocumentUri] nor a [MediaUri]. */
    data class Other(
        override val authority: String,
        val path: String,
        override val userId: Int? = null,
    ) : ContentUri {
        override fun toUri(): Uri {
            val builder =
                Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).encodedAuthority(fullAuthority)
            if (path.isNotEmpty()) {
                builder.encodedPath(if (path.startsWith("/")) path else "/$path")
            }
            return builder.build()
        }
    }
}

/**
 * Represents a MediaStore content URI (e.g. `content://[<userId>@](media)/...`).
 *
 * TODO(b/547995713): This is just an opaque string for now. Add media URI semantics.
 */
data class MediaUri(val path: String, override val userId: Int? = null) : ContentUri {
    override val authority: String
        get() = MediaStore.AUTHORITY

    override fun toUri(): Uri = ContentUri.Other(authority, path, userId).toUri()
}

/**
 * A strongly-typed representation of a DocumentsProvider [Uri]. Allows checking if a URI is a
 * document URI of a specific type without doing Binder calls.
 */
sealed interface DocumentUri : ContentUri {
    override val authority: String
    override val userId: Int?

    /** Converts this [DocumentUri] to an Android [Uri]. */
    override fun toUri(): Uri {
        val baseUri =
            when (this) {
                is Root -> DocumentsContract.buildRootUri(authority, rootId)
                is Tree -> DocumentsContract.buildTreeDocumentUri(authority, treeId)
                is TreeDocument ->
                    DocumentsContract.buildDocumentUriUsingTree(
                        DocumentsContract.buildTreeDocumentUri(authority, treeId),
                        documentId,
                    )
                is Document -> DocumentsContract.buildDocumentUri(authority, documentId)
            }
        return if (userId != null) {
            baseUri.buildUpon().encodedAuthority(fullAuthority).build()
        } else {
            baseUri
        }
    }

    /** Represents a root URI (e.g. `content://[<userId>@]<authority>/root/<rootId>`). */
    data class Root(
        override val authority: String,
        val rootId: String,
        override val userId: Int? = null,
    ) : DocumentUri

    /** Represents a tree URI (e.g. `content://[<userId>@]<authority>/tree/<treeId>`). */
    data class Tree(
        override val authority: String,
        val treeId: String,
        override val userId: Int? = null,
    ) : DocumentUri

    /**
     * Represents a document URI within a tree (e.g.
     * `content://[<userId>@]<authority>/tree/<treeId>/document/<documentId>`).
     */
    data class TreeDocument(
        override val authority: String,
        val treeId: String,
        val documentId: String,
        override val userId: Int? = null,
    ) : DocumentUri

    /**
     * Represents a document URI (e.g. `content://[<userId>@]<authority>/document/<documentId>`).
     */
    data class Document(
        override val authority: String,
        val documentId: String,
        override val userId: Int? = null,
    ) : DocumentUri
}

/**
 * Parses this [Uri] as a [ContentUri] if it is a valid content URI.
 *
 * Returns a [DocumentUri], [MediaUri], or [ContentUri.Other], or [Result.failure] if this is not a
 * valid content URI. It repeats some logic from [DocumentsContract], but avoids Binder calls to
 * validate if an authority exists or is a DocumentsProvider.
 *
 * @see [DocumentsContract.isDocumentUri]
 * @see [DocumentsContract.isRootUri]
 * @see [DocumentsContract.isTreeUri]
 */
fun Uri.toContentUri(): Result<ContentUri> {
    fun failure(msg: String) = Result.failure<ContentUri>(IllegalArgumentException("$msg: $this"))
    if (scheme != ContentResolver.SCHEME_CONTENT) {
        return failure("not a content URI")
    }
    val rawAuth = authority?.takeIf { it.isNotEmpty() } ?: return failure("missing authority")

    val atIndex = rawAuth.lastIndexOf('@')
    val (auth, userId) =
        if (atIndex != -1) {
            val parsedUserId =
                rawAuth.substring(0, atIndex).toIntOrNull()
                    ?: return failure("invalid user ID in authority")
            val parsedAuth =
                rawAuth.substring(atIndex + 1).takeIf { it.isNotEmpty() }
                    ?: return failure("missing authority after user ID")
            parsedAuth to parsedUserId
        } else {
            rawAuth to null
        }

    val path = encodedPath ?: return failure("missing path")

    if (auth == MediaStore.AUTHORITY) {
        return Result.success(MediaUri(path, userId))
    }

    val segments = pathSegments ?: emptyList()
    return when (segments.size) {
        2 -> {
            when (segments[0]) {
                PATH_ROOT -> Result.success(DocumentUri.Root(auth, segments[1], userId))
                PATH_TREE -> Result.success(DocumentUri.Tree(auth, segments[1], userId))
                PATH_DOCUMENT -> Result.success(DocumentUri.Document(auth, segments[1], userId))
                else -> Result.success(ContentUri.Other(auth, path, userId))
            }
        }
        4 -> {
            if (segments[0] == PATH_TREE && segments[2] == PATH_DOCUMENT) {
                Result.success(
                    DocumentUri.TreeDocument(
                        authority = auth,
                        treeId = segments[1],
                        documentId = segments[3],
                        userId = userId,
                    )
                )
            } else {
                Result.success(ContentUri.Other(auth, path, userId))
            }
        }
        else -> Result.success(ContentUri.Other(auth, path, userId))
    }
}

/**
 * Parses this [Uri] as a [DocumentUri] if it is a valid content URI and matches a known
 * DocumentsProvider URI pattern. Otherwise, returns a [Result.failure].
 */
fun Uri.toDocumentUri(): Result<DocumentUri> {
    return toContentUri().mapCatching { contentUri ->
        when (contentUri) {
            is DocumentUri -> contentUri
            else ->
                throw IllegalArgumentException(
                    "Expected DocumentUri, but found $contentUri in URI: $this"
                )
        }
    }
}

/**
 * Parses this [Uri] as a [MediaUri] if it is a valid content URI with the media authority.
 * Otherwise, returns a [Result.failure].
 */
fun Uri.toMediaUri(): Result<MediaUri> {
    return toContentUri().mapCatching { contentUri ->
        when (contentUri) {
            is MediaUri -> contentUri
            else ->
                throw IllegalArgumentException(
                    "Expected MediaUri, but found $contentUri in URI: $this"
                )
        }
    }
}
