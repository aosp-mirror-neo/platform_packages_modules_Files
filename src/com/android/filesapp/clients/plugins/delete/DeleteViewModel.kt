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

package com.android.filesapp.clients.plugins.delete

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.CapabilityMatch
import com.android.filesapp.shared.capability.Deletable
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * DeleteViewModel handles the logic for detecting deletable items in the selection and executing
 * the delete operation across all selected items.
 */
@HiltViewModel
class DeleteViewModel
@Inject
constructor(
    private val selection: Selection<Item>,
    private val navigator: Navigator,
    private val localServiceConnector: LocalServiceForActiveUserConnector,
) : ViewModel() {

    /**
     * Executes the deletion of all currently selected items.
     *
     * This method routes deletion of type-safe [Deletable] items through the
     * [LocalServiceForActiveUserConnector]. Once deletion is initiated, it clears the selection and
     * navigates back to the previous screen.
     */
    fun executeDelete() {
        viewModelScope.launch {
            val match = selection.match(Capability.DELETABLE).first()
            if (match is CapabilityMatch.Match) {
                val deletables = match.items.map { it.second }

                // Observe the service flow and execute the deletion once a non-null service is
                // emitted. Apply a timeout to prevent hanging indefinitely if the service fails to
                // connect.
                val service =
                    withTimeoutOrNull(3.seconds) {
                        localServiceConnector.service.first { it != null }
                    }

                if (service != null) {
                    service.enqueueDelete(deletables)
                    selection.clear()
                } else {
                    // TODO(b/500909776): Handle the timeout error.
                }
            }
            navigator.navigateUp()
        }
    }
}
