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

package com.android.filesapp.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.android.filesapp.R
import com.android.filesapp.shared.plugin.LocalPluginManager
import com.android.filesapp.shared.plugin.MultiSlot
import com.android.filesapp.shared.plugin.SingleSlot
import com.android.filesapp.shell.theme.LocalWindowSizeClass
import kotlinx.coroutines.launch

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun FilesScreen() {
    val windowSizeClass = LocalWindowSizeClass.current
    when (windowSizeClass.widthSizeClass) {
        WindowWidthSizeClass.Compact -> FilesScreenSmall()
        else -> FilesScreenLarge()
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun FilesScreenSmall() {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val pluginManager = LocalPluginManager.current

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                // FIX: Use the instance 'pluginManager', not the class name
                val sidebarItems = pluginManager.generateContentForSlot(MultiSlot.SIDEBAR_ITEMS)
                LazyColumn {
                    items(items = sidebarItems, key = { it.id }, contentType = { "plugin_item" }) {
                        item ->
                        item.content()
                    }
                }
            }
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { pluginManager.contentForSlot(SingleSlot.PRIMARY_TOP_BAR_SLOT) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                Icons.Default.Menu,
                                contentDescription = stringResource(id = R.string.show_roots_button),
                            )
                        }
                    },
                    actions = {
                        val actions =
                            pluginManager.generateContentForSlot(
                                MultiSlot.TOP_BAR_ACTION_ITEMS_SLOT,
                                maxItems = 3,
                            )
                        // Since generateContentForSlot returns a list, we just render them
                        actions.forEach { it.content() }
                    },
                )
            }
        ) { paddingValues ->
            Column(modifier = Modifier.padding(paddingValues)) {
                // FilterSection()
                // FileListSection()
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun FilesScreenLarge() {
    val pluginManager = LocalPluginManager.current

    PermanentNavigationDrawer(
        drawerContent = {
            PermanentDrawerSheet {
                val sidebarItems = pluginManager.generateContentForSlot(MultiSlot.SIDEBAR_ITEMS)
                LazyColumn {
                    items(items = sidebarItems, key = { it.id }, contentType = { "plugin_item" }) {
                        item ->
                        item.content()
                    }
                }
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { pluginManager.contentForSlot(SingleSlot.PRIMARY_TOP_BAR_SLOT) },
                    actions = {
                        val actions =
                            pluginManager.generateContentForSlot(
                                MultiSlot.TOP_BAR_ACTION_ITEMS_SLOT,
                                maxItems = 3,
                            )
                        actions.forEach { it.content() }
                    },
                )
            }
        ) { paddingValues ->
            Column(modifier = Modifier.padding(paddingValues)) {
                // FilterSection()
                // FileListSection()
            }
        }
    }
}
