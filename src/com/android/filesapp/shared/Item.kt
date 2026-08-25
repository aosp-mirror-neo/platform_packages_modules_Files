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

import android.os.Parcelable
import com.android.filesapp.shared.capability.ItemCapabilities
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Serializable @Parcelize @JvmInline value class DataSourceName(val value: String) : Parcelable

/**
 * A globally unique identifier for any [Item].
 *
 * The [ItemId] is a composite key consisting of the "source" backend that provided the [Item], the
 * specific unique ID within that source and the userId the item belongs to.
 *
 * This structure prevents collisions between different sources using identical internal IDs and
 * disambiguates items across multiple user profiles.
 *
 * ItemId implements Parcelable so it can be used as a key in Lazy layouts, which requires keys to
 * be saveable on the Bundle and thus parcelable.
 */
@Serializable
@Parcelize
data class ItemId(
    /** The source backend (e.g. "media_provider" or "com.google.android.apps.docs.storage"). */
    val source: DataSourceName,

    /** The ID that is unique to the source (e.g. a documentId or relative path). */
    val internalId: String,

    /** The profile/user this item belongs to. */
    val userId: Int,
) : Parcelable {
    override fun toString(): String = "${source.value}:$internalId:$userId"
}

/**
 * The primary interface for all entities that will be represented in the UI.
 *
 * Any object that will appear in the UI must implement this interface. This ensures that the UI
 * components have a consistent way to identify and display items with a base set of properties and
 * expectations that can be used to display and interact with the item.
 *
 * Data sources and the backend APIs that return them are responsible for converting from their own
 * domain specific concepts into the generic Item concepts. For example in DocumentsProvider the
 * [Document.COLUMN_DISPLAY_NAME] is extracted from a [Cursor] and put into the displayName field
 * and conversely a MediaProvider data source might take the full path, extract the final part and
 * use that in the displayName field.
 */
sealed interface Item {
    /** A globally unique ID for the Item. */
    val id: ItemId

    /** Name displayed in the UI. */
    val displayName: String

    /** The set of capabilities this item currently supports. */
    val capabilities: ItemCapabilities

    /** The time the item was last modified in milliseconds since epoch. */
    val lastModifiedMs: Long?
}
