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

import android.os.UserHandle
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.android.filesapp.clients.shared.composables.fileview.ItemsState
import com.android.filesapp.clients.shared.localservice.LocalServiceConnector
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.localservice.Query
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest

data class RecentsUiState(val itemsState: ItemsState)

/**
 * RecentsViewModel manages the state for the Recents screen.
 *
 * It provides [uiState] which includes a [ItemsState] for rendering recently accessed items.
 */
@HiltViewModel
class RecentsViewModel
@Inject
constructor(private val localServiceConnector: LocalServiceConnector) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val pagingData: Flow<PagingData<Item>> =
        localServiceConnector.service
            .filterNotNull()
            .flatMapLatest { service ->
                service
                    .query(
                        UserHandle.of(UserHandle.myUserId()),
                        Query.Recents,
                        PagingConfig(pageSize = 500),
                    )
                    .pagingData
            }
            .cachedIn(viewModelScope)

    val uiState = RecentsUiState(ItemsState(pagingData))

    fun onActivate(item: Item) {
        // TODO(b/466858418): Implement item activation.
        Log.d(TAG, "onActivate: ${item.id}")
    }

    companion object {
        private const val TAG = "RecentsViewModel"
    }
}
