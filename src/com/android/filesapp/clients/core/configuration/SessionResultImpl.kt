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

package com.android.filesapp.clients.core.configuration

import com.android.filesapp.clients.shared.configuration.SessionResult
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject
import kotlinx.coroutines.CompletableDeferred

/**
 * The concrete implementation of [SessionResult] and [SessionResultDeferred].
 *
 * This class implements both interfaces to provide a central point for managing the session result,
 * while ensuring that plugins only see the [SessionResult] interface and the hosting Activity can
 * wait for the result via [SessionResultDeferred].
 */
@ActivityRetainedScoped
class SessionResultImpl @Inject constructor() : SessionResult, SessionResultDeferred {
    /** The event that was called to finish the session. */
    private val resultDeferred = CompletableDeferred<ResultEvent>()

    override suspend fun awaitResult() = resultDeferred.await()

    /** Cancel the current session. */
    override fun cancel() {
        resultDeferred.complete(ResultEvent.Cancelled)
    }
}

/** Events emitted when a session concludes. */
sealed interface ResultEvent {
    /** The session was canceled by the user. */
    data object Cancelled : ResultEvent

    // TODO(b/507620846): Add `data class Success(val items: List<Item>)` when URI resolution is
    // implemented.
}
