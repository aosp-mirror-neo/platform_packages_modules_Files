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
 * The set of capabilities an item supports. When creating items, backends should provide a shared
 * handler (equal referentially) for each capability to minimize memory overhead.
 *
 * Example:
 * ```
 * class MyFile(override val id: ItemId, override val capabilities: ItemCapabilities) : Item
 *
 * // Backends create items with a shared handler
 * val handler = Deletable { items -> /* batch delete logic */ }
 * val file = MyFile(id, ItemCapabilities(deletable = handler))
 * ```
 */
data class ItemCapabilities(
    val deletable: Deletable?,
    val queryable: Queryable?,
    val parentQueryable: ParentQueryable?,
    val openable: Openable?,
    val sourceAttributable: SourceAttributable?,
    val uriResolvable: UriResolvable?,
    val childCreatable: ChildCreatable?,
    val exifMetadataRetrievable: ExifMetadataRetrievable? = null,
) {
    companion object {
        /**
         * Create [ItemCapabilities] with a subset of capabilities, with unspecified capabilities
         * set to null.
         */
        fun with(
            deletable: Deletable? = null,
            queryable: Queryable? = null,
            parentQueryable: ParentQueryable? = null,
            openable: Openable? = null,
            sourceAttributable: SourceAttributable? = null,
            uriResolvable: UriResolvable? = null,
            childCreatable: ChildCreatable? = null,
            exifMetadataRetrievable: ExifMetadataRetrievable? = null,
        ) =
            ItemCapabilities(
                deletable,
                queryable,
                parentQueryable,
                openable,
                sourceAttributable,
                uriResolvable,
                childCreatable,
                exifMetadataRetrievable,
            )

        /** Empty capability set. */
        val NONE = with()
    }

    /** A list of all capabilities supported by this item, derived from the presence of handlers. */
    val all: List<Capability<*>> =
        listOfNotNull(
            deletable?.let { Capability.DELETABLE },
            queryable?.let { Capability.QUERYABLE },
            parentQueryable?.let { Capability.PARENT_QUERYABLE },
            openable?.let { Capability.OPENABLE },
            sourceAttributable?.let { Capability.SOURCE_ATTRIBUTABLE },
            uriResolvable?.let { Capability.URI_RESOLVABLE },
            childCreatable?.let { Capability.CHILD_CREATABLE },
            exifMetadataRetrievable?.let { Capability.EXIF_METADATA_RETRIEVABLE },
        )

    /** Replace this object's capabilities with non-null capabilities from [other]. */
    fun overrideWith(other: ItemCapabilities): ItemCapabilities {
        return ItemCapabilities(
            deletable = other.deletable ?: deletable,
            queryable = other.queryable ?: queryable,
            parentQueryable = other.parentQueryable ?: parentQueryable,
            openable = other.openable ?: openable,
            sourceAttributable = other.sourceAttributable ?: sourceAttributable,
            uriResolvable = other.uriResolvable ?: uriResolvable,
            childCreatable = other.childCreatable ?: childCreatable,
            exifMetadataRetrievable = other.exifMetadataRetrievable ?: exifMetadataRetrievable,
        )
    }
}
