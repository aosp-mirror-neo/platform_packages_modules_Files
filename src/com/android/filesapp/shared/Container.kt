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

import com.android.filesapp.shared.capability.ItemCapabilities

/** A type that allows for "grouping" types of [Item]s that contain other [Item]s. */
sealed interface Container : Item

/**
 * Root is the apex of [Item]s
 *
 * A root represents something like a DocumentsProvider root or a device type in a POSIX filesystem
 * sense.
 */
data class Root(
    override val id: ItemId,
    override val displayName: String,
    override val lastModifiedMs: Long? = null,
    override val capabilities: ItemCapabilities = ItemCapabilities.NONE,

    /** The total number of bytes available in this root. */
    val totalBytes: Long?,

    /** The number of bytes available in this root. */
    val availableBytes: Long?,

    /** Whether this root is hosted strictly on local on-device storage. */
    val isLocalOnly: Boolean = false,

    /** Semantic category of this storage root. */
    val category: RootCategory = RootCategory.Other,
) : Container

/**
 * Directory is a concrete [Container] type.
 *
 * It overrides the supported fields in [Item]. It doesn't provide any additional fields at the
 * moment as the two file-specific fields above are not relevant to directories. Although this might
 * not be the case when it comes to size.
 */
data class Directory(
    override val id: ItemId,
    override val displayName: String,
    override val lastModifiedMs: Long?,
    override val capabilities: ItemCapabilities = ItemCapabilities.NONE,
) : Container
