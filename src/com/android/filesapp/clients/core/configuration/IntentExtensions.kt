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

package com.android.filesapp.clients.core.configuration

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.SessionType

/**
 * Aggregates all requested MIME types into a unique set for content filtering.
 *
 * It merges the primary [Intent.getType] with supplementary types in [Intent.EXTRA_MIME_TYPES].
 * This is critical for picker functional parity, as callers may specify a broad category (e.g.,
 * image types) while also providing specific subtypes to ensure the resulting selection satisfies
 * their processing requirements.
 */
fun Intent.getMimeTypes(): Set<String> {
    val types = mutableSetOf<String>()
    type?.let { types.add(it) }
    getStringArrayExtra(Intent.EXTRA_MIME_TYPES)?.let { types.addAll(it) }
    return types
}

/**
 * Safely extracts a boolean flag, defaulting to false to ensure a predictable base state.
 *
 * This centralization prevents inconsistent handling of missing extras (which Android's
 * getBooleanExtra requires a default for) and simplifies checks for critical picker behavior such
 * as [Intent.EXTRA_LOCAL_ONLY] or [Intent.EXTRA_ALLOW_MULTIPLE].
 */
fun Intent.getBoolean(extra: String): Boolean = getBooleanExtra(extra, false)

/**
 * Retrieves a string extra with implicit validation for existence and non-emptiness.
 *
 * By returning null for empty strings, this ensures that UI components or business logic don't
 * attempt to process blank metadata, such as an empty [Intent.EXTRA_TITLE] during file creation.
 */
fun Intent.getString(extra: String): String? = getStringExtra(extra)?.takeIf { it.isNotEmpty() }

/**
 * Identifies if the caller requires files that can be opened for processing.
 *
 * This filter is used to exclude virtual documents that lack a direct representation on the
 * filesystem.
 */
fun Intent.isOpenableOnly(): Boolean = hasCategory(Intent.CATEGORY_OPENABLE)

/**
 * Extracts a custom instruction or label to be displayed to the user during selection.
 *
 * The [DocumentsContract.EXTRA_PROMPT] allows external applications to provide context for the pick
 * operation (e.g., "Select a backup file"). We capture this to allow the UI layer to dynamically
 * update headers or accessibility announcements to match caller intent.
 */
fun Intent.getPrompt(): String? = getString(DocumentsContract.EXTRA_PROMPT)

/**
 * Checks if the ingress intent requested the visibility of advanced storage devices.
 *
 * Derived from [DocumentsContract.EXTRA_SHOW_ADVANCED], this flag allows the application to
 * automatically expand its sidebar or root list to include system-level or internal storage
 * locations that are typically suppressed for standard users but required by power users or
 * developers.
 */
fun Intent.showsAdvanced(): Boolean = getBoolean(DocumentsContract.EXTRA_SHOW_ADVANCED)

/**
 * Resolves a tree document URI for this [Uri], preserving cross-user information if present.
 *
 * @return The tree document URI if this is already a tree URI or a convertible document URI, or
 *   null otherwise.
 */
private fun Uri.treeDocumentUriOrNull(): Uri? {
    if (DocumentsContract.isTreeUri(this)) {
        return this
    }
    if (pathSegments.size < 2 || pathSegments[0] != "document") {
        return null
    }
    val docId = DocumentsContract.getDocumentId(this)
    val hostAuthority = host ?: authority ?: return null
    val baseTreeUri = DocumentsContract.buildTreeDocumentUri(hostAuthority, docId)
    return if (encodedAuthority != null && encodedAuthority != hostAuthority) {
        baseTreeUri.buildUpon().encodedAuthority(encodedAuthority).build()
    } else {
        baseTreeUri
    }
}

/**
 * Mutates and configures this intent with the resulting picked URIs and corresponding intent
 * permissions mimicking standard DocumentsUI behaviour.
 */
fun Intent.setSafResult(uris: List<Uri>, type: SessionType, mimeTypes: Set<String>?): Intent {
    // Note: This is an unexpected scenario since the UI selection buttons are appropriately
    // disabled to prevent returning empty lists. Throwing an error here prevents future callers
    // from bypassing that selection disabling logic and ending up in this invalid state, which
    // would violate the SAF API contract.
    require(uris.isNotEmpty()) { "Cannot build SAF result with an empty list of URIs" }

    if (uris.size == 1) {
        val uri = uris.first()
        this.data =
            if (type == SessionType.OpenDocumentTree) {
                requireNotNull(uri.treeDocumentUriOrNull()) {
                    "Cannot convert non-document URI to a tree document URI: $uri"
                }
            } else {
                uri
            }
    } else {
        val resolvedMimeTypes = mimeTypes?.toTypedArray() ?: arrayOf("*/*")
        val clipData = ClipData(null, resolvedMimeTypes, ClipData.Item(uris.first()))
        uris.drop(1).forEach { clipData.addItem(ClipData.Item(it)) }
        this.clipData = clipData
    }

    // Grant appropriate permissions mimicking DocumentsUI ActionHandler
    when (type) {
        SessionType.GetContent -> {
            this.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        SessionType.OpenDocumentTree -> {
            this.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            )
        }
        SessionType.OpenDocument,
        SessionType.CreateDocument -> {
            this.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
        else -> {
            // Include SessionType.Manager, SessionType.Viewer - Do not grant anything
            Log.e("IntentExtensions", "Attempted to finishWithItems in a non-picker session: $type")
        }
    }

    return this
}

/** Parses the [Intent] into a [RuntimeConfiguration] for the system session. */
fun Intent.toRuntimeConfiguration(): RuntimeConfiguration {
    val type =
        when (this.action) {
            Intent.ACTION_OPEN_DOCUMENT -> SessionType.OpenDocument
            Intent.ACTION_CREATE_DOCUMENT -> SessionType.CreateDocument
            Intent.ACTION_GET_CONTENT -> SessionType.GetContent
            Intent.ACTION_OPEN_DOCUMENT_TREE -> SessionType.OpenDocumentTree
            else -> SessionType.Manager
        }

    return when (type) {
        SessionType.OpenDocument,
        SessionType.GetContent ->
            RuntimeConfiguration(
                type = type,
                localOnly = this.getBoolean(Intent.EXTRA_LOCAL_ONLY),
                mimeTypes = this.getMimeTypes(),
                allowMultiple = this.getBoolean(Intent.EXTRA_ALLOW_MULTIPLE),
                openableOnly = this.isOpenableOnly(),
                excludeSelf = this.getBoolean(DocumentsContract.EXTRA_EXCLUDE_SELF),
                prompt = this.getPrompt(),
                showAdvanced = this.showsAdvanced(),
            )
        SessionType.CreateDocument ->
            RuntimeConfiguration(
                type = type,
                localOnly = this.getBoolean(Intent.EXTRA_LOCAL_ONLY),
                mimeTypes = this.getMimeTypes(),
                title = this.getString(Intent.EXTRA_TITLE),
                openableOnly = this.isOpenableOnly(),
                excludeSelf = this.getBoolean(DocumentsContract.EXTRA_EXCLUDE_SELF),
                prompt = this.getPrompt(),
                showAdvanced = this.showsAdvanced(),
            )
        SessionType.OpenDocumentTree ->
            RuntimeConfiguration(
                type = type,
                localOnly = this.getBoolean(Intent.EXTRA_LOCAL_ONLY),
                excludeSelf = this.getBoolean(DocumentsContract.EXTRA_EXCLUDE_SELF),
                prompt = this.getPrompt(),
                showAdvanced = this.showsAdvanced(),
            )
        SessionType.Manager ->
            RuntimeConfiguration(
                type = type,
                allowMultiple = true,
                showAdvanced = this.showsAdvanced(),
            )
        else -> RuntimeConfiguration(type = type, showAdvanced = this.showsAdvanced())
    }
}

/**
 * Constructs an [Intent.ACTION_VIEW] intent for opening a file URI with permissions and task flags.
 *
 * @param uri The content URI of the file to view.
 * @param mimeType The MIME type string of the file.
 * @param isWriteSupported Whether write permission should also be granted.
 * @param isDesktop Whether to include task flags for opening in a new window in desktop mode.
 * @return The configured view [Intent].
 */
fun buildViewIntent(
    uri: Uri,
    mimeType: String?,
    isWriteSupported: Boolean = false,
    isDesktop: Boolean = false,
): Intent {
    val intent = Intent(Intent.ACTION_VIEW)
    val normalizedMimeType = Intent.normalizeMimeType(mimeType)
    if (normalizedMimeType != null) {
        intent.setDataAndType(uri, normalizedMimeType)
    } else {
        intent.data = uri
    }

    var flags =
        Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_NEW_TASK
    if (isWriteSupported) {
        flags = flags or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
    if (isDesktop) {
        flags = flags or Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
    }
    intent.flags = flags
    return intent
}
