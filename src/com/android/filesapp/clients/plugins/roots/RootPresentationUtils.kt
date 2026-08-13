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

package com.android.filesapp.clients.plugins.roots

import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.RootCategory

/** Maps a [RootCategory] to its expected [PluginContent.Order] priority. */
fun RootCategory.toOrder(): Order =
    when (this) {
        RootCategory.Recents -> Order(1)
        RootCategory.HomeScreen -> Order(2)
        RootCategory.Images -> Order(3)
        RootCategory.Video -> Order(4)
        RootCategory.Audio -> Order(5)
        RootCategory.Documents -> Order(6)
        RootCategory.Downloads -> Order(7)
        RootCategory.Screenshots -> Order(8)
        RootCategory.Local -> Order(9)
        RootCategory.LinuxVm -> Order(10)
        RootCategory.Mtp -> Order(11)
        RootCategory.Sd -> Order(12)
        RootCategory.Usb -> Order(13)
        RootCategory.Trash -> Order(14)
        RootCategory.Files -> Order(15)
        RootCategory.Other -> Order(16)
        RootCategory.Hidden -> Order(Int.MAX_VALUE)
    }

/** Filters a list of [Root]s according to the session constraints in [RuntimeConfiguration]. */
fun List<Root>.filterForSession(config: RuntimeConfiguration): List<Root> = filter { root ->
    // Always filter out hidden roots from the roots list.
    if (root.category == RootCategory.Hidden) {
        return@filter false
    }

    // Filter out non-local roots when EXTRA_LOCAL_ONLY was specified.
    if (config.localOnly && !root.isLocalOnly) {
        return@filter false
    }

    true
}

/**
 * Orders a list of [Root]s by category [Order] priority and then alphabetically by display name.
 *
 * @param orderProvider Maps a [RootCategory] to its [Order]. Defaults to [toOrder].
 */
fun List<Root>.orderRoots(
    orderProvider: (RootCategory) -> Order = RootCategory::toOrder
): List<Root> =
    sortedWith(
        compareBy<Root> { orderProvider(it.category) }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
    )
