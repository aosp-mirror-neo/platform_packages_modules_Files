/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.filesapp.core.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.filesapp.R
import com.android.filesapp.shared.plugin.LocalSlotRenderer
import com.android.filesapp.shared.plugin.MultiSlot
import com.android.filesapp.shared.plugin.SingleSlot

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun FilesScreen() {
    val pluginManager = LocalSlotRenderer.current

    Skeleton(
        rootsList = { onRootClicked ->
            val sidebarItems =
                pluginManager.generateContentForSlot(
                    MultiSlot.SIDEBAR_ITEMS,
                    maxItems = Int.MAX_VALUE,
                )
            LazyColumn(
                modifier = Modifier.fillMaxHeight().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items = sidebarItems, key = { it.id }, contentType = { "plugin_item" }) { item
                    ->
                    item.content()
                }
            }
        },
        topBar = { showNavIcon, onNavIconClicked ->
            TopAppBar(
                title = {
                    pluginManager.contentForSlot(SingleSlot.PRIMARY_TOP_BAR_SLOT, maxItems = 1)
                },
                navigationIcon = {
                    if (showNavIcon) {
                        IconButton(onClick = onNavIconClicked) {
                            Icon(
                                Icons.Default.Menu,
                                contentDescription = stringResource(id = R.string.show_roots_button),
                            )
                        }
                    }
                },
                actions = {
                    val actions =
                        pluginManager.generateContentForSlot(
                            MultiSlot.TOP_BAR_ACTION_ITEMS_SLOT,
                            maxItems = 3,
                        )
                    actions.forEach { it.content() }
                },
            )
        },
        content = {
            Column {
                // FilterSection()
                // FileListSection()
            }
        },
        bottomBar = {
            // Breadcrumb or other bottom bar content
        },
    )
}
