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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.plugins.roots.RootsViewModel
import com.android.filesapp.clients.shared.composables.SidebarItem
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.ui.SourceAttributableIcon
import com.android.filesapp.clients.shared.ui.obtainViewModel
import com.android.filesapp.shared.capability.SourceAttributable
import com.android.filesapp.shared.localservice.LoadingResponse

/**
 * A composable that displays the list of available storage roots.
 *
 * This component is powered by the [RootsViewModel] and uses a reactive flow to efficiently render
 * the items. It is intended to be used within the application's sidebar.
 */
@Composable
fun RootsList(viewModel: RootsViewModel = obtainViewModel()) {
    val navigator = LocalNavigator.current
    val primaryRoute by navigator.primaryRoute.collectAsStateWithLifecycle()
    val rootsResult by viewModel.roots.collectAsStateWithLifecycle()

    val result = rootsResult
    if (result is LoadingResponse.Success) {
        val roots = result.data
        Column {
            for (item in roots) {
                key(item.id) {
                    val route = Route.Directory(item.id.source, item.id.internalId, item.id.userId)
                    val isSelected = route.matchesSelectedRoute(primaryRoute)

                    // For certain types of Drawables they come with a single foreground colour that
                    // is hardcoded. To support dynamic colours this tints them appropriately using
                    // the specified MaterialTheme (which has built in dynamic colour support).
                    val tintColor =
                        if (isSelected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            .toArgb()

                    SidebarItem(
                        labelText = item.displayName,
                        icon = { RootIcon(item.capabilities.sourceAttributable, tintColor) },
                        route = route,
                    )
                }
            }
        }
    }
}

@Composable
private fun DefaultRootIcon() {
    // TODO(b/530876951): Choose a more suitable default.
    Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(24.dp))
}

@Composable
private fun RootIcon(attr: SourceAttributable?, tintColor: Int) {
    SourceAttributableIcon(
        capability = attr,
        size = 24.dp,
        tint = Color(tintColor),
        fallback = { DefaultRootIcon() },
    )
}
