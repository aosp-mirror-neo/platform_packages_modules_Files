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

package com.android.filesapp.clients.core

import com.android.filesapp.clients.shared.ActivityMain
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.shared.Item
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * Coordinates concerns between Navigation and the user Selection state.
 *
 * This class ensures that `SelectionImpl` and `Navigator` (from the `shared` layer) remain
 * completely decoupled by orchestrating their behavior at the `core` layer. It acts as an
 * independent mediator that watches for navigation events and instructs the selection state
 * accordingly.
 */
@ActivityRetainedScoped
class SelectionNavigationCoordinator
@Inject
constructor(
    private val navigator: Navigator,
    private val selection: Selection<Item>,
    @ActivityMain private val scope: CoroutineScope,
) {
    init {
        // The first route is emitted on start, which could inadvertently clear the selection on
        // session restore. We drop it and listen for subsequent primary route changes to clear
        // selection.
        scope.launch { navigator.primaryRoute.drop(1).collect { selection.clear() } }
    }
}
