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

import com.android.filesapp.shared.Item

/**
 * The result of a capability request. It currently supports either a full match (all items possess
 * the capability) or a no-match (one or more items are missing the capability).
 *
 * Implementations should ensure handlers use referential equality. This allows items to be grouped
 * by handler so that the action can be executed in bulk across the selection.
 *
 * Example:
 * ```
 * selection.match(Capability.DELETABLE).collect { match ->
 *     when (match) {
 *         is CapabilityMatch.Match -> {
 *             // All items are deletable; group them by their handler and run the action
 *             deleteButton.isEnabled = true
 *             deleteButton.setOnClickListener {
 *                 match.items.groupBy({ it.second }, { it.first })
 *                     .forEach { (handler, items) -> handler.delete(items) }
 *             }
 *         }
 *         is CapabilityMatch.NoMatch -> {
 *             deleteButton.isEnabled = false
 *         }
 *     }
 * }
 * ```
 */
sealed interface CapabilityMatch<out T> {
    /** Every item in the selection supports the required capability. */
    data class Match<T>(val items: List<Pair<Item, T>>) : CapabilityMatch<T>

    /** One or more items in the selection are missing the required capability. */
    object NoMatch : CapabilityMatch<Nothing>
}
