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

package com.android.filesapp.clients.core.launcher

import android.content.Context
import android.content.Intent
import android.os.UserHandle
import android.util.Log
import com.android.filesapp.clients.core.configuration.buildViewIntent
import com.android.filesapp.clients.shared.launcher.ItemLauncher
import com.android.filesapp.shared.File
import com.android.filesapp.shared.extensions.runInUserContext
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject

/**
 * Concrete implementation of [ItemLauncher] that unwraps [File] properties, resolves URIs, and
 * launches external activities via [Context].
 *
 * Scoped to [ActivityRetainedScoped] to support injecting activity-retained dependencies such as
 * Session in the future.
 */
@ActivityRetainedScoped
class ItemLauncherImpl @Inject constructor(@param:ApplicationContext private val context: Context) :
    ItemLauncher {

    /** Resolves the URI for the provided [File] and launches the default viewer application. */
    override suspend fun open(file: File) {
        val resolvable = file.capabilities.uriResolvable
        if (resolvable == null) {
            Log.w(TAG, "Cannot open file without UriResolvable capability: ${file.id}")
            return
        }

        val uri = resolvable.resolve(redacted = false)
        // TODO(b/548149636): Support isDesktop mode in the future.
        val intent =
            buildViewIntent(
                uri = uri,
                mimeType = file.mimeType.value,
                // TODO(b/550517723): Pass the read-write ability when available.
                isWriteSupported = false,
                isDesktop = false,
            )
        launchIntent(intent, file.id.userId)
    }

    /** Launches the provided [intent] in the target user context of [userId]. */
    private fun launchIntent(intent: Intent, userId: Int) {
        val userHandle = UserHandle.of(userId)
        context
            .runInUserContext(userHandle) { userContext -> userContext.startActivity(intent) }
            .onFailure { e -> Log.e(TAG, "Failed to launch intent: $intent", e) }
    }

    companion object {
        private const val TAG = "ItemLauncherImpl"
    }
}
