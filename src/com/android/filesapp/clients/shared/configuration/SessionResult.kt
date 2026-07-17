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

package com.android.filesapp.clients.shared.configuration

import com.android.filesapp.shared.capability.UriResolvable

/**
 * An interface that can be used to finish the current Activity.
 *
 * This interface allows plugins to signal that the user has finished their task without needing a
 * direct reference to the hosting Activity or its completion logic. It lives in the `shared` module
 * to ensure that feature plugins can remain decoupled from the concrete `core` implementations.
 */
interface SessionResult {
    /** Signals that the session has been canceled. */
    fun cancel()

    /**
     * Resolves the provided capabilities to URIs, constructs an output Intent, and concludes the
     * session returning the items back to the caller.
     *
     * @param resolvables The list of items capable of providing a URI.
     * @param redacted Whether to signal the URI resolvers to provide a URI that returns redacted
     *   content.
     */
    suspend fun finishWithUriResolvers(resolvables: List<UriResolvable>, redacted: Boolean)
}
