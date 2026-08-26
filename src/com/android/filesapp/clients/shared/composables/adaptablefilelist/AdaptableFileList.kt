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

package com.android.filesapp.clients.shared.composables.adaptablefilelist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.res.stringResource
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.adaptablefilelist.layout.Layout
import com.android.filesapp.clients.shared.composables.fileview.EmptyDirectoryView
import com.android.filesapp.clients.shared.composables.fileview.ItemInteractionState
import com.android.filesapp.clients.shared.composables.fileview.ItemsState
import com.android.filesapp.clients.shared.composables.fileview.NavigationState
import com.android.filesapp.clients.shared.composables.fileview.getLinearRange
import com.android.filesapp.clients.shared.composables.fileview.interaction.ItemIntent
import com.android.filesapp.clients.shared.composables.fileview.interaction.LocalCurrentDownKeyEvent
import com.android.filesapp.clients.shared.composables.fileview.interaction.trackDownKey
import com.android.filesapp.clients.shared.composables.fileview.rememberItemIntentHandler
import com.android.filesapp.clients.shared.composables.fileview.rememberItemInteractionState
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import com.android.filesapp.shared.Item

/**
 * AdaptableFileList renders a list of items based on the provided [ItemsState]. It handles paging
 * and adapts to different row layouts depending on the active layout strategy.
 *
 * This component acts as a central coordinator for selection, interaction, and data fetching,
 * delegating the actual UI rendering of headers and items to the [Layout] slot-based system.
 *
 * @param isItemEnabled Predicate that determines whether an item is enabled and interactive.
 *   Disabled items cannot be selected, focused, or activated.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AdaptableFileList(
    state: ItemsState,
    layout: Layout,
    modifier: Modifier = Modifier,
    isItemEnabled: (Item) -> Boolean = { true },
) {
    val lazyListState = rememberLazyListState()
    val selection = LocalSelection.current
    val navigationState = rememberSaveable { mutableStateOf(NavigationState()) }
    val isDesktop = LocalAdaptiveProperties.current.isDesktop
    val currentDownKeyEvent = remember { mutableStateOf<KeyEvent?>(null) }
    val pagingItems = state.items.collectAsLazyPagingItems()

    val handleIntent =
        rememberItemIntentHandler(
            selection = selection,
            navigationState = navigationState,
            onActivate = layout.onActivate,
            getItemsInRange = { start, end ->
                getLinearRange(pagingItems.itemSnapshotList.items, start, end)
            },
        )
    // Make it wrap-content only on Mobile.
    val columnModifier = if (isDesktop) modifier.fillMaxSize() else modifier
    val childModifier = if (isDesktop) Modifier.fillMaxSize() else Modifier

    CompositionLocalProvider(LocalCurrentDownKeyEvent provides currentDownKeyEvent) {
        Column(modifier = columnModifier.trackDownKey(currentDownKeyEvent)) {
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
                    LazyColumn(state = lazyListState, modifier = childModifier) {
                        with(layout) { Header() }

                        items(count = pagingItems.itemCount, key = pagingItems.itemKey { it.id }) {
                            index ->
                            val item = pagingItems[index] ?: return@items

                            val interactionState =
                                rememberItemInteractionState(
                                    itemId = item.id,
                                    selection = selection,
                                    navigationState = navigationState,
                                    isDesktop = isDesktop,
                                    isEnabled = isItemEnabled(item),
                                )

                            val scope =
                                ListItemScopeImpl(
                                    item = item,
                                    interactionState = interactionState,
                                    // On Mobile we don't show the bottom divider for the last item.
                                    hideBottomDivider =
                                        !isDesktop && (index == pagingItems.itemCount - 1),
                                    onIntent = { intent -> handleIntent(item, intent) },
                                )

                            with(layout) { scope.ItemContent() }
                        }
                    }
                }
            }
        }
    }
}

/** Encapsulates list item dependencies for composables defined by the active layout. */
private data class ListItemScopeImpl(
    override val item: Item,
    override val interactionState: State<ItemInteractionState>,
    override val hideBottomDivider: Boolean,
    override val onIntent: (ItemIntent) -> Unit,
) : ListItemScope
