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

package com.android.filesapp.clients.plugins.recents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.android.filesapp.clients.shared.LocalServiceForActiveUser
import com.android.filesapp.clients.shared.composables.fileview.ItemsState
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.isManager
import com.android.filesapp.clients.shared.launcher.ItemLauncher
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.shared.Directory
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.localservice.Query
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class RecentsUiState(val itemsState: ItemsState)

/**
 * RecentsViewModel manages the state for the Recents screen.
 *
 * It provides [uiState] which includes a [ItemsState] for rendering recently accessed items.
 */
@HiltViewModel
class RecentsViewModel
@Inject
constructor(
    private val navigator: Navigator,
    private val localServiceConnector: LocalServiceForActiveUserConnector,
    private val session: Session,
    private val itemLauncher: ItemLauncher,
) : ViewModel() {

    private val isVisible: Flow<Boolean> =
        navigator.primaryRoute
            .map { it == Route.Recents || it == Route.Suggested }
            .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeService: Flow<LocalServiceForActiveUser?> =
        isVisible.flatMapLatest { visible ->
            if (visible) localServiceConnector.service else flowOf(null)
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val pagingData: Flow<PagingData<Item>> =
        activeService
            .flatMapLatest { service ->
                service?.let { connectedService ->
                    connectedService.query(Query.Recents, PagingConfig(pageSize = 500)).pagingData
                } ?: emptyFlow()
            }
            .cachedIn(viewModelScope)

    val uiState = RecentsUiState(ItemsState(pagingData))

    /** Handles item activation by navigating into directories or opening files in manager mode. */
    fun onActivate(item: Item) {
        if (item is Directory) {
            navigator.navigate(Route.Directory(item.id))
        } else if (item is File && session.state.isManager) {
            viewModelScope.launch { itemLauncher.open(item) }
        }
    }
}
