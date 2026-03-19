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

/**
 * Item is the generic type for [File]s, [Directory]s. The ItemFormatting.kt contains composable
 * functions to render [Item] metadata in a formatted way.
 */
interface Item {
    /** Stable identifier. */
    val id: String

    /** The set of operations this item currently supports. */
    val capabilities: ItemCapabilities

    /** Name displayed to users. */
    val displayName: String

    /** Last modified timestamp in milliseconds. */
    val lastModifiedMs: Long
}
