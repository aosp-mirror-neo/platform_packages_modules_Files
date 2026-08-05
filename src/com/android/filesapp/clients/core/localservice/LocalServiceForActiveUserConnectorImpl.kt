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

package com.android.filesapp.clients.core.localservice

import com.android.filesapp.clients.shared.ActivityBackground
import com.android.filesapp.clients.shared.LocalServiceForActiveUser
import com.android.filesapp.clients.shared.localservice.LocalServiceConnector
import com.android.filesapp.clients.shared.localservice.LocalServiceForActiveUserConnector
import com.android.filesapp.clients.shared.user.UserMonitor
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Implementation of [LocalServiceForActiveUserConnector] that combines the active [LocalService]
 * with the active user profile from [UserMonitor].
 */
@ActivityRetainedScoped
class LocalServiceForActiveUserConnectorImpl
@Inject
constructor(
    private val localServiceConnector: LocalServiceConnector,
    private val userMonitor: UserMonitor,
    @param:ActivityBackground private val scope: CoroutineScope,
) : LocalServiceForActiveUserConnector {
    override val service: StateFlow<LocalServiceForActiveUser?> =
        combine(
                localServiceConnector.service,
                userMonitor.state.map { it.activeProfile.handle }.distinctUntilChanged(),
            ) { localService, activeUserHandle ->
                if (localService == null) {
                    null
                } else {
                    LocalServiceForActiveUserImpl(
                        delegate = localService,
                        userHandle = activeUserHandle,
                    )
                }
            }
            .stateIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = null,
            )
}
