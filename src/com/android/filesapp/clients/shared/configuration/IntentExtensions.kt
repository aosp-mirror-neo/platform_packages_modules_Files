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

package com.android.filesapp.clients.shared.configuration

import android.content.Intent
import android.provider.DocumentsContract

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
