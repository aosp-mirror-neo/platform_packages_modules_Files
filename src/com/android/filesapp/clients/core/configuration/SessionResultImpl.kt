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

import android.content.Intent
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.SessionResult
import com.android.filesapp.clients.shared.configuration.setSafResult
import com.android.filesapp.shared.capability.UriResolvable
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
class SessionResultImpl @Inject constructor(private val session: Session) :
    SessionResult, SessionResultDeferred {
    /** The event that was called to finish the session. */
    private val resultDeferred = CompletableDeferred<ResultEvent>()

    override suspend fun awaitResult() = resultDeferred.await()

    /** Cancel the current session. */
    override fun cancel() {
        resultDeferred.complete(ResultEvent.Cancelled)
    }

    override suspend fun finishWithUriResolvers(
        resolvables: List<UriResolvable>,
        redacted: Boolean,
    ) {
        // We only extract URIs for items which support resolution.
        val uris = resolvables.map { it.resolve(redacted = redacted) }

        if (uris.isEmpty()) {
            cancel()
            return
        }

        // TODO(b/530863849): Consider adding a limit (e.g. 500) to the number of returned items
        // to avoid triggering a TransactionTooLargeException during IPC.
        val output = Intent().setSafResult(uris, session.state.type, session.state.mimeTypes)
        resultDeferred.complete(ResultEvent.Success(output))
    }
}

/** Events emitted when a session concludes. */
sealed interface ResultEvent {
    /** The session was canceled by the user. */
    data object Cancelled : ResultEvent

    /** The session successfully processed the items, generating an intent. */
    data class Success(val intent: Intent) : ResultEvent
}
