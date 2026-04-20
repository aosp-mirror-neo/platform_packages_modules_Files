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

package com.android.filesapp.clients.plugins.roots.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.plugins.roots.RootsViewModel
import com.android.filesapp.clients.shared.composables.SidebarItem
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.ui.obtainViewModel
import com.android.filesapp.shared.localservice.LoadingResponse

/**
 * A composable that displays the list of available storage roots.
 *
 * This component is powered by the [RootsViewModel] and uses a reactive flow to efficiently render
 * the items. It is intended to be used within the application's sidebar.
 */
@Composable
fun RootsList(viewModel: RootsViewModel = obtainViewModel()) {
    val rootsResult by viewModel.roots.collectAsState()

    if (rootsResult is LoadingResponse.Success) {
        val roots = (rootsResult as LoadingResponse.Success).data
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (item in roots) {
                SidebarItem(
                    labelText = item.displayName,
                    icon = Icons.Default.Favorite,
                    route = Route.Directory(item.id.source, item.id.internalId, item.id.userId),
                )
            }
        }
    }
}
