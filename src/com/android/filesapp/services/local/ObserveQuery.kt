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

package com.android.filesapp.services.local

import android.annotation.SuppressLint
import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.android.filesapp.shared.localservice.FlowResult
import com.android.filesapp.shared.localservice.LoadingResponse
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn

private const val TAG = "QueryObserver"

/**
 * Performs the ContentProvider query specified in the [uri], then observes the returned cursor and
 * re-queries when a change is signalled.
 *
 * @param context The ser-specific context where the query is run.
 * @param backgroundDispatcher The dispatcher to run any operations performing Binder calls.
 * @param uri The URI of the content to query.
 * @param projection Fields to read from the cursor.
 * @param limit The max number of rows to read from the cursor.
 * @param queryArgs Optional arguments to pass to the ContentProvider query.
 * @param handler The function to read rows from the cursor. Runs on [backgroundDispatcher].
 */
@SuppressLint("Recycle")
fun <T : Any> observeQuery(
    context: Context,
    backgroundDispatcher: CoroutineDispatcher,
    uri: Uri,
    projection: Array<String>,
    limit: Int?,
    queryArgs: Bundle? = null,
    handler: (Cursor) -> T?,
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
                                        // get queued to the handler.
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
                                    // Yield only if the mapper returns a non-null item
                                    handler(cursor)?.let { yield(it) }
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
