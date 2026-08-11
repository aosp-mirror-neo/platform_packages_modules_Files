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

package com.android.filesapp.shared.capability

/**
 * Capabilities define what items in the application can do, like being deleted.
 *
 * There are 3 different components to defining and interacting with Item and Capability.
 * - Providers (ItemCapability): Data backends provide a shared capability handler for each item.
 * - Requests (Capability): Plugins ask if the selection supports a capability (e.g. the
 *   DeletePlugin might check if all items in the selection are deletable).
 * - Results (CapabilityMatch): If all items in the selection support the capability, the feature
 *   gets type-safe results which enable the ability to execute handlers that perform the
 *   capability.
 */

/**
 * A key used to request a specific capability from a selection. Use these keys to ensure that an
 * action only runs if every selected item supports it.
 */
class Capability<T> private constructor(val mask: Long, val extract: (ItemCapabilities) -> T?) {
    companion object {
        /** Represents the absence of any capability. */
        val NONE = Capability(0L) { null }

        /** Requirement that all items in a selection must be deletable. */
        val DELETABLE = Capability(1L shl 0) { it.deletable }

        /** Requirement that an item must be queryable (i.e. have children). */
        val QUERYABLE = Capability(1L shl 1) { it.queryable }

        /** Requirement that an item must be queryable for its parent. */
        val PARENT_QUERYABLE = Capability(1L shl 2) { it.parentQueryable }

        /** Requirement that an item must be openable. */
        val OPENABLE = Capability(1L shl 3) { it.openable }

        /** Requirement that an item must have a source icon. */
        val SOURCE_ATTRIBUTABLE = Capability(1L shl 4) { it.sourceAttributable }

        /** Requirement that an item can be resolved to a URI. */
        val URI_RESOLVABLE = Capability(1L shl 5) { it.uriResolvable }

        /** Requirement that an item can create children within it. */
        val CHILD_CREATABLE = Capability(1L shl 6) { it.childCreatable }

        /** Requirement that an item must support EXIF metadata retrieval. */
        val EXIF_METADATA_RETRIEVABLE = Capability(1L shl 7) { it.exifMetadataRetrievable }

        /** Requirement that an item must support querying its path. */
        val PATH_QUERYABLE = Capability(1L shl 8) { it.pathQueryable }

        /** Requirement that an item supports searching its contents. */
        val SEARCHABLE = Capability(1L shl 9) { it.searchable }
    }
}
