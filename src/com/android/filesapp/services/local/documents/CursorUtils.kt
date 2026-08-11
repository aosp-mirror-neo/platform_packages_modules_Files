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

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import androidx.core.database.getLongOrNull
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LoadingResponse
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn

sealed interface DocumentsQuery {
    val authority: String
    val uri: Uri
    val queryArgs: Bundle?
        get() = null

    data class Document(override val authority: String, val documentId: EntryId.Document) :
        DocumentsQuery {
        override val uri: Uri
            get() = DocumentsContract.buildDocumentUri(authority, documentId.value)
    }

    data class Children(override val authority: String, val parentDocumentId: String) :
        DocumentsQuery {
        override val uri: Uri
            get() = DocumentsContract.buildChildDocumentsUri(authority, parentDocumentId)
    }

    data class Recents(override val authority: String, val rootId: String) : DocumentsQuery {
        override val uri: Uri
            get() = DocumentsContract.buildRecentDocumentsUri(authority, rootId)
    }

    data class Search(override val authority: String, val rootId: String, val query: String) :
        DocumentsQuery {
        override val uri: Uri
            get() = DocumentsContract.buildSearchDocumentsUri(authority, rootId, query)

        override val queryArgs: Bundle
            get() =
                Bundle().apply {
                    if (query.isNotEmpty()) {
                        putString(DocumentsContract.QUERY_ARG_DISPLAY_NAME, query)
                    }
                }
    }

    data class SubtreeSearch(
        override val authority: String,
        val parentDocumentId: String,
        val query: String,
    ) : DocumentsQuery {
        override val uri: Uri
            get() =
                DocumentsContract.buildSearchDocumentsUri(
                    DocumentsContract.buildDocumentUri(authority, parentDocumentId),
                    query,
                )

        override val queryArgs: Bundle
            get() =
                Bundle().apply {
                    if (query.isNotEmpty()) {
                        putString(DocumentsContract.QUERY_ARG_DISPLAY_NAME, query)
                    }
                }
    }
}

fun loadRootsForAuthority(
    context: Context,
    backgroundDispatcher: CoroutineDispatcher,
    authority: String,
    limit: Int,
): FlowResult<List<DocumentsRoot>> {
    val uri = DocumentsContract.buildRootsUri(authority)
    val projection =
        arrayOf(
            DocumentsContract.Root.COLUMN_ROOT_ID,
            DocumentsContract.Root.COLUMN_DOCUMENT_ID,
            DocumentsContract.Root.COLUMN_TITLE,
            DocumentsContract.Root.COLUMN_AVAILABLE_BYTES,
            // TODO(b/504409533): Drive throws when this column is requested (it should not).
            DocumentsContract.Root.COLUMN_CAPACITY_BYTES,
            DocumentsContract.Root.COLUMN_FLAGS,
        )
    data class Index(
        val rootId: Int,
        val documentId: Int,
        val title: Int,
        val capacityBytes: Int?,
        val availableBytes: Int?,
        val flags: Int,
    )
    var index: Index? = null
    return observeQuery(context, backgroundDispatcher, uri, projection, limit) { cursor ->
        if (index == null) {
            index =
                Index(
                    rootId = cursor.getColumnIndexOrThrow(DocumentsContract.Root.COLUMN_ROOT_ID),
                    documentId =
                        cursor.getColumnIndexOrThrow(DocumentsContract.Root.COLUMN_DOCUMENT_ID),
                    title = cursor.getColumnIndexOrThrow(DocumentsContract.Root.COLUMN_TITLE),
                    capacityBytes =
                        optional(
                            cursor.getColumnIndex(DocumentsContract.Root.COLUMN_CAPACITY_BYTES)
                        ),
                    availableBytes =
                        optional(
                            cursor.getColumnIndex(DocumentsContract.Root.COLUMN_AVAILABLE_BYTES)
                        ),
                    flags = cursor.getColumnIndexOrThrow(DocumentsContract.Root.COLUMN_FLAGS),
                )
        }
        DocumentsRoot(
            authority,
            rootId = EntryId.Root(cursor.getString(index.rootId)),
            documentId = EntryId.Document(cursor.getString(index.documentId)),
            displayName = cursor.getString(index.title),
            capacityBytes = index.capacityBytes?.let { cursor.getLongOrNull(it) },
            availableBytes = index.availableBytes?.let { cursor.getLongOrNull(it) },
            flags = RootFlags(cursor.getInt(index.flags)),
        )
    }
}

fun loadDocuments(
    context: Context,
    backgroundDispatcher: CoroutineDispatcher,
    query: DocumentsQuery,
): FlowResult<List<Document>> {
    val projection =
        arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_FLAGS,
        )
    data class Index(
        val id: Int,
        val displayName: Int,
        val size: Int?,
        val lastModifiedMs: Int?,
        val mimeType: Int?,
        val flags: Int,
    )
    var index: Index? = null
    return observeQuery(
        context,
        backgroundDispatcher,
        query.uri,
        projection,
        null,
        query.queryArgs,
    ) { cursor ->
        if (index == null) {
            index =
                Index(
                    id =
                        cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                    displayName =
                        cursor.getColumnIndexOrThrow(
                            DocumentsContract.Document.COLUMN_DISPLAY_NAME
                        ),
                    size = optional(cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)),
                    lastModifiedMs =
                        optional(
                            cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                        ),
                    mimeType =
                        optional(
                            cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                        ),
                    flags = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_FLAGS),
                )
        }
        Document(
            query.authority,
            id = EntryId.Document(cursor.getString(index.id)),
            displayName = cursor.getString(index.displayName),
            size = index.size?.let { cursor.getLong(it) },
            lastModifiedMs = index.lastModifiedMs?.let { cursor.getLong(it) },
            mimeType = MimeType(index.mimeType?.let { cursor.getString(it) }),
            flags = DocumentFlags(cursor.getInt(index.flags)),
        )
    }
}

private fun optional(index: Int): Int? =
    if (index == -1) {
        null
    } else {
        index
    }

/**
 * Performs the DocumentsProvider query specified in the [uri], then observes the returned cursor
 * and re-queries when a change is signalled.
 *
 * @param context The ser-specific context where the query is run.
 * @param backgroundDispatcher The dispatcher to run any operations performing Binder calls.
 * @param uri The URI of the root(s) or document(s) to query.
 * @param projection Fields to read from the cursor.
 * @param limit The max number of rows to read from the cursor.
 * @param handler The function to read rows from the cursor. Runs on [backgroundDispatcher].
 */
@SuppressLint("Recycle")
private fun <T> observeQuery(
    context: Context,
    backgroundDispatcher: CoroutineDispatcher,
    uri: Uri,
    projection: Array<String>,
    limit: Int?,
    queryArgs: Bundle? = null,
    handler: (Cursor) -> T,
): FlowResult<List<T>> =
    channelFlow {
            try {
                // TODO(b/505174337): Configure ANR timeout.
                context.contentResolver.acquireUnstableContentProviderClient(uri)?.use { client ->
                    val args = queryArgs ?: Bundle()
                    if (limit != null) {
                        args.putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
                    }
                    while (true) {
                        // TODO(b/512281882): A CancellationSignal should cancel this call when the
                        // coroutine is cancelled, but it's not propagated to the provider right
                        // now.
                        client.query(uri, projection, args, /* cancellationSignal= */ null)?.use {
                            cursor ->
                            // Start tracking content changes from this cursor immediately.
                            val contentChanged = MutableStateFlow(false)
                            val observer =
                                object : ContentObserver(Handler(Looper.getMainLooper())) {
                                    override fun onChange(selfChange: Boolean) {
                                        super.onChange(selfChange)
                                        // Guard against multiple consecutive notifications that
                                        // get queued
                                        // to the handler.
                                        if (contentChanged.value) {
                                            return
                                        }
                                        contentChanged.value = true
                                        cursor.unregisterContentObserver(this)
                                    }
                                }
                            cursor.registerContentObserver(observer)
                            val allItems = sequence {
                                while (cursor.moveToNext() && !contentChanged.value) {
                                    yield(handler(cursor))
                                }
                            }
                            if (contentChanged.value) {
                                continue
                            }
                            val items =
                                if (limit != null) {
                                        allItems.take(limit)
                                    } else {
                                        allItems
                                    }
                                    .toList()
                            send(LoadingResponse.Success(items))
                            // Wait for a notification change on the cursor.
                            contentChanged.first { it }
                        }
                            ?: run {
                                send(LoadingResponse.Error(IOException("query: null cursor")))
                                break
                            }
                    }
                } ?: send(LoadingResponse.Error(IOException("query: null client")))
            } catch (e: Exception) {
                send(LoadingResponse.Error(e))
            }
        }
        .flowOn(backgroundDispatcher)
