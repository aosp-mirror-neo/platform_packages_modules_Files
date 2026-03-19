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

package com.android.filesapp.clients.shared.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import javax.inject.Inject

/** Production implementation of [DocumentsProviderClient] that delegates to [ContentResolver]. */
class DocumentsProviderClientImpl
@Inject
constructor(private val contentResolver: ContentResolver) : DocumentsProviderClient {

    override fun queryMediaProviderFileRecents(): DocumentsProviderResults? {
        val authority = "com.android.providers.media.documents"
        val rootId = "files_root"
        val uri = DocumentsContract.buildRecentDocumentsUri(authority, rootId)
        return query(uri, authority)
    }

    private fun query(uri: Uri, authority: String): DocumentsProviderResults? {
        // TODO(b/466858418): support queryArgs in the future.
        val cursor = contentResolver.query(uri, null, null, null, null)
        // TODO(b/466858418): Get the real userId from the context.
        return cursor?.let { DocumentsProviderResultsImpl(it, authority, 0) }
    }
}
