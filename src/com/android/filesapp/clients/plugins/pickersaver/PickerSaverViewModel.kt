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

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.filesapp.R
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.SessionResult
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.localservice.LocalServiceConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.user.UserMonitor
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.CapabilityMatch
import com.android.filesapp.shared.capability.UriResolvable
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.ResolveTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Holds the reactive state for a CreateDocument session.
 *
 * @property fileName The target file name for the new document.
 * @property hasInteracted Whether the user has interacted with the file name input. This is used to
 *   defer showing validation errors until after interaction occurs.
 * @property customErrorResId An optional string resource ID representing an asynchronous error,
 *   such as a creation failure.
 */
data class CreateDocumentState(
    val fileName: String = "",
    val hasInteracted: Boolean = false,
    val customErrorResId: Int? = null,
)

@HiltViewModel
class PickerSaverViewModel
@Inject
constructor(
    private val session: Session,
    private val selection: Selection<Item>,
    private val sessionResult: SessionResult,
    private val navigator: Navigator,
    private val localServiceConnector: LocalServiceConnector,
    private val userMonitor: UserMonitor,
) : ViewModel() {

    private val _createDocumentState by lazy {
        MutableStateFlow(CreateDocumentState(fileName = session.state.title ?: ""))
    }

    /** Reactive state for a CreateDocument session. */
    val createDocumentState: StateFlow<CreateDocumentState> by lazy { _createDocumentState }

    /** Target file name for a CreateDocument session. */
    val fileName: StateFlow<String> by lazy {
        _createDocumentState
            .map { it.fileName }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = session.state.title ?: "",
            )
    }

    /** Updates [fileName] state only when in a CreateDocument session. */
    fun setFileName(name: String) {
        if (session.state.type == SessionType.CreateDocument) {
            _createDocumentState.update {
                it.copy(fileName = name, hasInteracted = true, customErrorResId = null)
            }
        }
    }

    /** String resource ID for the active file name error, otherwise null. */
    val fileNameError: StateFlow<Int?> by lazy {
        _createDocumentState
            .map { state ->
                when {
                    state.customErrorResId != null -> state.customErrorResId
                    state.hasInteracted && state.fileName.isEmpty() ->
                        R.string.file_name_error_empty
                    else -> null
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = null,
            )
    }

    private val route: Flow<Route.Directory?> =
        navigator.primaryRoute.map { it as? Route.Directory }.distinctUntilChanged()

    /** Resolves the current directory item targeted by the active navigation route. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val directoryItem: StateFlow<LoadingResponse<Item>> by lazy {
        combine(localServiceConnector.service, route, userMonitor.state) {
                service,
                activeRoute,
                userState ->
                if (service == null || activeRoute == null) {
                    flowOf(LoadingResponse.Loading())
                } else {
                    service.resolve(
                        userState.activeProfile.handle,
                        ResolveTarget.ItemId(activeRoute.itemId),
                    )
                }
            }
            .flatMapLatest { it }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                LoadingResponse.Loading(),
            )
    }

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
            SessionType.OpenDocumentTree ->
                directoryItem
                    .map { dir ->
                        val item = (dir as? LoadingResponse.Success)?.data
                        item?.capabilities?.uriResolvable != null
                    }
                    .stateIn(
                        scope = viewModelScope,
                        started = SharingStarted.WhileSubscribed(5000),
                        initialValue = false,
                    )
            SessionType.CreateDocument -> {
                combine(directoryItem, _createDocumentState, fileNameError) { dir, state, err ->
                        val item = (dir as? LoadingResponse.Success)?.data
                        item?.capabilities?.childCreatable != null &&
                            err == null &&
                            state.fileName.isNotEmpty()
                    }
                    .stateIn(
                        scope = viewModelScope,
                        started = SharingStarted.WhileSubscribed(5000),
                        initialValue = false,
                    )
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
                    val item = (directoryItem.value as? LoadingResponse.Success)?.data
                    item?.capabilities?.uriResolvable?.let { resolvable ->
                        sessionResult.finishWithUriResolvers(listOf(resolvable), redacted = false)
                    }
                }
                SessionType.CreateDocument -> {
                    val item = (directoryItem.value as? LoadingResponse.Success)?.data
                    val creatable = item?.capabilities?.childCreatable
                    val name = _createDocumentState.value.fileName
                    if (creatable != null && name.isNotEmpty()) {
                        val rawMimeType = session.state.mimeTypes.firstOrNull()
                        val mimeType =
                            if (rawMimeType.isNullOrBlank() || rawMimeType == "*/*") {
                                MimeType.File("application/octet-stream")
                            } else {
                                MimeType(rawMimeType)
                            }
                        // ChildCreatable.create is main-safe and executes its IO operations on the
                        // background dispatcher.
                        creatable
                            .create(name, mimeType)
                            .onSuccess { createdItem ->
                                val resolvable = createdItem.capabilities.uriResolvable
                                if (resolvable != null) {
                                    sessionResult.finishWithUriResolvers(
                                        listOf(resolvable),
                                        redacted = false,
                                    )
                                } else {
                                    Log.e(
                                        TAG,
                                        "Created item does not possess UriResolvable capability: $name",
                                    )
                                    emitSaveError()
                                }
                            }
                            .onFailure { e ->
                                Log.e(TAG, "Failed to create document: $name", e)
                                emitSaveError()
                            }
                    }
                }
                SessionType.Manager,
                SessionType.Viewer -> {
                    // No-op
                }
            }
        }
    }

    private fun emitSaveError() {
        _createDocumentState.update { it.copy(customErrorResId = R.string.save_error) }
    }

    fun onSecondaryActionClick() {
        sessionResult.cancel()
    }

    companion object {
        private const val TAG = "PickerSaverViewModel"
    }
}
