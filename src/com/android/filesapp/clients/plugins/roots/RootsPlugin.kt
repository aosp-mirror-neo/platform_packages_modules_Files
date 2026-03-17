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

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import com.android.filesapp.clients.plugins.roots.data.RootsDataSource
import com.android.filesapp.clients.shared.ActivityCoroutineScope
import com.android.filesapp.clients.shared.IoDispatcher
import com.android.filesapp.clients.shared.composables.SidebarItem
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.MultiSlotRegistration
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transform

/**
 * RootsPlugin is responsible for generating the sidebar items that represent [DocumentsProvider]
 * roots. The [RootsDataSource] is responsible for retrieving the data (and keeping it fresh) then
 * this plugin converts it into a flow of [PluginContent] that the Compose tree will render. When a
 * root is added/changed or removed, the [Flow] will be updated and this will cause a recomposition.
 *
 * TODO(b/466858418): Move the [rootsFlow] and caching logic into a ViewModel.
 */
@ActivityRetainedScoped
class RootsPlugin
@Inject
constructor(
    private val dataSource: RootsDataSource,
    @param:IoDispatcher private val dispatcher: CoroutineDispatcher,
    @param:ActivityCoroutineScope private val activityScope: CoroutineScope,
) : Plugin {

    // Local cache to ensure PluginContent instances are stable across Flow emissions.
    private val contentCache = mutableMapOf<String, PluginContent>()

    private val rootsFlow =
        dataSource.roots
            .transform {
                emit(it)
                delay(300)
            }
            // Use conflate after the transform to ensure that if multiple updates occur during the
            // 300ms delay, only the latest state is retained. This acts as a throttle that drops
            // intermediate emissions, preventing a bottleneck when the system is under heavy load,
            // e.g. during a bulk package installation.
            .conflate()
            .flowOn(dispatcher)
            .stateIn(
                scope = activityScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = emptyList(),
            )

    override val id: String = "roots_plugin"

    override val multiSlotRegistrations =
        listOf(
            MultiSlotRegistration(
                type = MultiSlot.SIDEBAR_ITEMS,
                produceContent = ::produceSidebarContent,
            )
        )

    /**
     * Produces sidebar content but ensures to cache the content against the key such that a new
     * emission on the DataSource doesn't cause a recomposition for any of the items that are
     * identical.
     */
    private fun produceSidebarContent() =
        rootsFlow
            .map { roots ->
                val uniqueRoots = roots.sortedWith(RootsComparator).distinctBy { it.stableId }

                val validKeys = mutableSetOf<String>()

                val result =
                    uniqueRoots.map { rootItem ->
                        validKeys.add(rootItem.stableId)

                        contentCache.getOrPut(rootItem.stableId) {
                            PluginContent(
                                id = rootItem.stableId,
                                priority = rootItem.order,
                                content = {
                                    SidebarItem(
                                        labelText = rootItem.title,
                                        icon = Icons.Default.Favorite,
                                        route =
                                            Route.Directory(
                                                authority = rootItem.authority,
                                                rootId = rootItem.rootId,
                                                documentId = rootItem.documentId,
                                            ),
                                    )
                                },
                            )
                        }
                    }

                contentCache.keys.retainAll(validKeys)

                result
            }
            .distinctUntilChanged()
}
