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

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Defines the primary purpose of the current application session based on the ingress intent.
 *
 * This categorization allows the UI and business logic to adapt to specific picker or management
 * modes without branching on raw intent actions throughout the codebase.
 */
enum class SessionType {
    /** The user is picking one or more existing documents to open. */
    OpenDocument,

    /** The user is choosing a location and name to create a new document. */
    CreateDocument,

    /** The user is picking content via the GET_CONTENT contract. */
    GetContent,

    /** The user is selecting a directory tree to grant persistent access. */
    OpenDocumentTree,

    /** The application is running in standard file management mode. */
    Manager,

    /** The application is viewing a document. */
    Viewer,
}

/**
 * An immutable snapshot of the application's configuration for the current session.
 *
 * It centralizes the operating mode and runtime parameters into a single, type-safe object that can
 * be easily consumed by ViewModels and Composables. These values are typically derived from the
 * ingress Intent extras supplied by the calling application and are considered unchanged throughout
 * the lifetime of the session.
 *
 * @property type The high-level mode the application is operating in.
 * @property localOnly Whether the calling app requested only local files, excluding cloud
 *   providers.
 * @property mimeTypes The set of MIME types, explicitly supplied via the incoming Intent from the
 *   calling app, used to filter the displayed content.
 * @property allowMultiple Whether the calling app allows selecting more than one item.
 * @property title An optional title provided by the caller, often used in CreateDocument mode.
 * @property openableOnly Whether only items that can be opened (via ContentResolver) should be
 *   shown.
 * @property excludeSelf Whether the application should exclude its own roots from the session.
 * @property prompt A custom string provided by the caller to be displayed in the UI.
 * @property showAdvanced Whether the application should show advanced storage options by default.
 */
data class RuntimeConfiguration(
    val type: SessionType = SessionType.Manager,
    val localOnly: Boolean = false,
    val mimeTypes: Set<String> = emptySet(),
    val allowMultiple: Boolean = false,
    val title: String? = null,
    val openableOnly: Boolean = false,
    val excludeSelf: Boolean = false,
    val prompt: String? = null,
    val showAdvanced: Boolean = false,
    // TODO(b/507620846): Add support for DocumentsContract.EXTRA_INITIAL_URI to allow callers to
    // specify a starting location for the picker.
    // TODO(b/507620846): Add support for DocumentsContract.EXTRA_EXCLUDED_USERS to handle private
    // space isolation in the picker.
)

private val PickerSessionTypes =
    setOf(
        SessionType.OpenDocument,
        SessionType.CreateDocument,
        SessionType.GetContent,
        SessionType.OpenDocumentTree,
    )

/** Returns whether the application is currently operating in a picker mode. */
val RuntimeConfiguration.isPicker: Boolean
    get() = type in PickerSessionTypes

/** Returns whether the application is currently operating in standard file management mode. */
val RuntimeConfiguration.isManager: Boolean
    get() = type == SessionType.Manager

/** Returns whether the application is operating in either management or picker mode. */
val RuntimeConfiguration.isManagerOrPicker: Boolean
    get() = isManager || isPicker

/** Global provider for accessing the session configuration within the Compose tree. */
val LocalRuntimeConfiguration =
    staticCompositionLocalOf<RuntimeConfiguration> { error("No RuntimeConfiguration provided") }
