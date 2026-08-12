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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import com.android.filesapp.clients.shared.composables.fileview.ItemsState
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.localservice.LoadingResponse
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel for the roots list in the sidebar.
 *
 * It connects to the [LocalServiceForActiveUserConnector] and observes the available storage roots
 * on the device.
 */
@HiltViewModel
class RootsViewModel
@Inject
constructor(
    private val localServiceForActiveUserConnector: LocalServiceForActiveUserConnector,
    private val navigator: Navigator,
    private val session: Session,
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val roots: StateFlow<LoadingResponse<List<Root>>> =
        localServiceForActiveUserConnector.service
            .flatMapLatest { service ->
                if (service == null) {
                    flowOf(LoadingResponse.Loading())
                } else {
                    service.observeRoots().map { response ->
                        response.map { roots ->
                            if (session.state.localOnly) {
                                roots.filter { it.isLocalOnly }
                            } else {
                                roots
                            }
                        }
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), LoadingResponse.Loading())

    val itemsState =
        ItemsState(
            items =
                roots.map { response ->
                    if (response is LoadingResponse.Success) {
                        PagingData.from(response.data.filterIsInstance<Item>())
                    } else {
                        PagingData.empty()
                    }
                }
        )

    fun navigateToRoot(item: Item) {
        navigator.navigate(Route.Directory(item.id))
    }
}
