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
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.android.filesapp.plugins.roots.data.RootsDataSource
import com.android.filesapp.shared.IoDispatcher
import com.android.filesapp.shared.plugin.MultiSlot
import com.android.filesapp.shared.plugin.MultiSlotRegistration
import com.android.filesapp.shared.plugin.Order
import com.android.filesapp.shared.plugin.Plugin
import com.android.filesapp.shared.plugin.PluginContent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.map

/**
 * RootsPlugin is responsible for generating the sidebar items that represent [DocumentsProvider]
 * roots. The [RootsDataSource] is responsible for retrieving the data (and keeping it fresh) then
 * this plugin converts it into a flow of [PluginContent] that the Compose tree will render. When a
 * root is added/changed or removed, the [Flow] will. be updated and this will cause a
 * recomposition.
 */
class RootsPlugin : Plugin {
    private val context: Context
    private val dispatcher: CoroutineDispatcher
    internal val dataSource: RootsDataSource

    /** Constructor for Hilt to perform constructor injection. */
    @Inject
    constructor(
        @ApplicationContext context: Context,
        @IoDispatcher dispatcher: CoroutineDispatcher,
    ) : this(context, dispatcher, RootsDataSource(context, dispatcher))

    /** Constructor for tests to inject their own fake data source. */
    @VisibleForTesting
    constructor(context: Context, dispatcher: CoroutineDispatcher, dataSource: RootsDataSource) {
        this.context = context
        this.dispatcher = dispatcher
        this.dataSource = dataSource
    }

    // Local cache to ensure PluginContent instances are stable across Flow emissions.
    private val contentCache = mutableMapOf<String, PluginContent>()

    override val id: String = "roots_plugin"

    override val multiSlotRegistrations =
        listOf(
            MultiSlotRegistration(
                type = MultiSlot.SIDEBAR_ITEMS,
                produceContent = ::produceSidebarContent,
            )
        )

    /**
     * Produces sidebar content but ensures to memoize the content against the key such that a new
     * emission on the DataSource doesn't cause a recomposition for any of the items that are
     * identical.
     */
    private fun produceSidebarContent() =
        dataSource.roots.map { roots ->
            val currentCacheKeys = roots.map { "${it.key}_${it.title}" }.toSet()
            contentCache.keys.retainAll(currentCacheKeys)

            roots.map { rootItem ->
                val cacheKey = "${rootItem.key}_${rootItem.title}"
                contentCache.getOrPut(cacheKey) {
                    PluginContent(
                        id = rootItem.key,
                        priority = Order.FIRST,
                        content = { rootDrawerItem(title = rootItem.title) },
                    )
                }
            }
        }
}

/** Stateless UI component to convert to [NavigationDrawerItem] */
@Composable
private fun rootDrawerItem(title: String) {
    NavigationDrawerItem(
        label = { Text(title) },
        selected = false,
        icon = { Icon(Icons.Default.Favorite, contentDescription = null) },
        shape = RoundedCornerShape(50.dp),
        onClick = { /* No implementation just yet. */ },
    )
}
