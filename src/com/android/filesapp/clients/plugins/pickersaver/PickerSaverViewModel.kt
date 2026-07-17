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

package com.android.filesapp.clients.plugins.pickersaver

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.SessionResult
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.CapabilityMatch
import com.android.filesapp.shared.capability.UriResolvable
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class PickerSaverViewModel
@Inject
constructor(
    private val session: Session,
    private val selection: Selection<Item>,
    private val sessionResult: SessionResult,
) : ViewModel() {

    /** Indicates whether the primary picker action is enabled. */
    val isPrimaryActionEnabled: StateFlow<Boolean> =
        when (session.state.type) {
            SessionType.GetContent,
            SessionType.OpenDocument ->
                selection
                    .match(Capability.URI_RESOLVABLE)
                    .map { it is CapabilityMatch.Match }
                    .stateIn(
                        scope = viewModelScope,
                        started = SharingStarted.WhileSubscribed(5000),
                        initialValue = false,
                    )
            SessionType.OpenDocumentTree -> {
                // TODO(b/530863658): Implement OpenDocumentTree enablement check
                MutableStateFlow(false)
            }
            SessionType.CreateDocument -> {
                // TODO(b/530862787): Implement CreateDocument enablement check
                MutableStateFlow(false)
            }
            SessionType.Manager,
            SessionType.Viewer -> {
                MutableStateFlow(false)
            }
        }

    fun onPrimaryActionClick() {
        viewModelScope.launch {
            when (session.state.type) {
                SessionType.GetContent,
                SessionType.OpenDocument -> {
                    // Extract exactly the UriResolvable capability
                    val resolvables: List<UriResolvable> =
                        selection.state.value.items.mapNotNull { it.capabilities.uriResolvable }
                    // TODO(b/530863872): Support the redacted toggle and pass the value here once
                    // implemented
                    sessionResult.finishWithUriResolvers(resolvables, redacted = false)
                }
                SessionType.OpenDocumentTree -> {
                    // TODO(b/530863658): Implement OpenDocumentTree action
                }
                SessionType.CreateDocument -> {
                    // TODO(b/530862787): Implement CreateDocument action
                }
                SessionType.Manager,
                SessionType.Viewer -> {
                    // No-op
                }
            }
        }
    }

    fun onSecondaryActionClick() {
        sessionResult.cancel()
    }
}
