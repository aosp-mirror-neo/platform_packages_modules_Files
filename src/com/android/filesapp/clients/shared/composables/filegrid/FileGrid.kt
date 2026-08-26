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

package com.android.filesapp.clients.shared.composables.filegrid

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.fileview.EmptyDirectoryView
import com.android.filesapp.clients.shared.composables.fileview.ItemsState
import com.android.filesapp.clients.shared.composables.fileview.NavigationState
import com.android.filesapp.clients.shared.composables.fileview.getLinearRange
import com.android.filesapp.clients.shared.composables.fileview.interaction.LocalCurrentDownKeyEvent
import com.android.filesapp.clients.shared.composables.fileview.interaction.trackDownKey
import com.android.filesapp.clients.shared.composables.fileview.rememberItemIntentHandler
import com.android.filesapp.clients.shared.composables.fileview.rememberItemInteractionState
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.shared.Item

/**
 * FileGrid renders a grid of items based on the provided [ItemsState]. It acts similarly to
 * [com.android.filesapp.clients.shared.composables.adaptablefilelist.AdaptableFileList] but uses
 * [LazyVerticalGrid] for layout.
 *
 * @param isItemEnabled Predicate that determines whether an item is enabled and interactive.
 *   Disabled items cannot be selected, focused, or activated.
 */
@Composable
fun FileGrid(
    state: ItemsState,
    onActivate: (Item) -> Unit,
    modifier: Modifier = Modifier,
    isItemEnabled: (Item) -> Boolean = { true },
) {
    val lazyGridState = rememberLazyGridState()
    val selection = LocalSelection.current
    val navigationState = rememberSaveable { mutableStateOf(NavigationState()) }
    val currentDownKeyEvent = remember { mutableStateOf<KeyEvent?>(null) }
    val pagingItems = state.items.collectAsLazyPagingItems()

    val handleIntent =
        rememberItemIntentHandler(
            selection = selection,
            navigationState = navigationState,
            onActivate = onActivate,
            getItemsInRange = { start, end ->
                getLinearRange(pagingItems.itemSnapshotList.items, start, end)
            },
        )

    CompositionLocalProvider(LocalCurrentDownKeyEvent provides currentDownKeyEvent) {
        Column(modifier = modifier.fillMaxSize().trackDownKey(currentDownKeyEvent)) {
            when {
                pagingItems.loadState.refresh is LoadState.Loading &&
                    pagingItems.itemCount == 0 -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                pagingItems.loadState.refresh is LoadState.Error -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.file_list_failed_loading_files))
                    }
                }

                pagingItems.itemCount == 0 -> {
                    EmptyDirectoryView()
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 160.dp),
                        state = lazyGridState,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(count = pagingItems.itemCount, key = pagingItems.itemKey { it.id }) {
                            index ->
                            val item = pagingItems[index] ?: return@items

                            val interactionState =
                                rememberItemInteractionState(
                                    itemId = item.id,
                                    selection = selection,
                                    navigationState = navigationState,
                                    isEnabled = isItemEnabled(item),
                                )

                            GridItem(item, interactionState) { intent ->
                                handleIntent(item, intent)
                            }
                        }
                    }
                }
            }
        }
    }
}
