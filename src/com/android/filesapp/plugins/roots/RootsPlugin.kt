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

package com.android.filesapp.plugins.roots

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import com.android.filesapp.plugins.roots.data.RootsDataSource
import com.android.filesapp.shared.plugin.MultiSlot
import com.android.filesapp.shared.plugin.Order
import com.android.filesapp.shared.plugin.Plugin
import com.android.filesapp.shared.plugin.PluginContent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * RootsPlugin is responsible for generating the sidebar items that represent [DocumentsProvider]
 * roots. The [RootsDataSource] is responsible for retrieving the data (and keeping it fresh) then
 * this plugin converts it into a flow of [PluginContent] that the Compose tree will render. When a
 * root is added/changed or removed, the [Flow] will. be updated and this will cause a
 * recomposition.
 */
internal class RootsPlugin @Inject constructor(@ApplicationContext private val context: Context) :
    Plugin {
    /**
     * The data source that provides the roots data and interfaces with the [DocumentsProvider] API.
     */
    private val dataSource = RootsDataSource(context)

    override val id: String = "roots_plugin"

    /** Supports UI only in the sidebar. */
    override val supportedSlots = setOf(MultiSlot.SIDEBAR_ITEMS)

    /**
     * Produces a [Flow] of roots for the sidebar. These are collected from the underlying data
     * source and passed onto the [Flow].
     */
    override fun produceContentForSlot(slot: MultiSlot): Flow<List<PluginContent>> {
        return when (slot) {
            MultiSlot.SIDEBAR_ITEMS -> {
                dataSource.roots.map { roots ->
                    roots.map { rootItem ->
                        PluginContent(
                            id = rootItem.key,
                            priority = Order.FIRST,
                            content = {
                                NavigationDrawerItem(
                                    label = { Text(rootItem.title) },
                                    selected = false,
                                    onClick = { /* Navigate */ },
                                    icon = { Icon(Icons.Default.Favorite, null) },
                                )
                            },
                        )
                    }
                }
            }

            // Return empty flow for unsupported slots, this should never be called as we've
            // registered ONLY for the slot above.
            else -> flowOf(emptyList())
        }
    }
}
