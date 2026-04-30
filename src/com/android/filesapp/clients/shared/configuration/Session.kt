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

import android.content.Intent
import android.provider.DocumentsContract
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.scopes.ActivityRetainedScoped
import javax.inject.Inject

/**
 * A central coordinator for managing the lifecycle and parsing of the application session.
 *
 * By being scoped to the activity's retained component, it ensures that once an intent is parsed,
 * the resulting [RuntimeConfiguration] remains stable across configuration changes (like rotations)
 * while being easily accessible to ViewModels.
 */
@ActivityRetainedScoped
class Session @Inject constructor() {

    /** The current immutable snapshot of the application's session configuration. */
    var state by mutableStateOf(RuntimeConfiguration())
        private set

    /**
     * Initializes the session by parsing the provided ingress [Intent].
     *
     * This should be called early in the activity lifecycle (e.g., onCreate or onNewIntent) to
     * establish the application's operating mode and constraints.
     */
    fun initialize(intent: Intent) {
        val type =
            when (intent.action) {
                Intent.ACTION_OPEN_DOCUMENT -> SessionType.OpenDocument
                Intent.ACTION_CREATE_DOCUMENT -> SessionType.CreateDocument
                Intent.ACTION_GET_CONTENT -> SessionType.GetContent
                Intent.ACTION_OPEN_DOCUMENT_TREE -> SessionType.OpenDocumentTree
                else -> SessionType.Manager
            }

        state =
            when (type) {
                SessionType.OpenDocument,
                SessionType.GetContent ->
                    RuntimeConfiguration(
                        type = type,
                        localOnly = intent.getBoolean(Intent.EXTRA_LOCAL_ONLY),
                        mimeTypes = intent.getMimeTypes(),
                        allowMultiple = intent.getBoolean(Intent.EXTRA_ALLOW_MULTIPLE),
                        openableOnly = intent.isOpenableOnly(),
                        excludeSelf = intent.getBoolean(DocumentsContract.EXTRA_EXCLUDE_SELF),
                        prompt = intent.getPrompt(),
                        showAdvanced = intent.showsAdvanced(),
                    )
                SessionType.CreateDocument ->
                    RuntimeConfiguration(
                        type = type,
                        localOnly = intent.getBoolean(Intent.EXTRA_LOCAL_ONLY),
                        mimeTypes = intent.getMimeTypes(),
                        title = intent.getString(Intent.EXTRA_TITLE),
                        openableOnly = intent.isOpenableOnly(),
                        excludeSelf = intent.getBoolean(DocumentsContract.EXTRA_EXCLUDE_SELF),
                        prompt = intent.getPrompt(),
                        showAdvanced = intent.showsAdvanced(),
                    )
                SessionType.OpenDocumentTree ->
                    RuntimeConfiguration(
                        type = type,
                        localOnly = intent.getBoolean(Intent.EXTRA_LOCAL_ONLY),
                        excludeSelf = intent.getBoolean(DocumentsContract.EXTRA_EXCLUDE_SELF),
                        prompt = intent.getPrompt(),
                        showAdvanced = intent.showsAdvanced(),
                    )
                SessionType.Manager ->
                    RuntimeConfiguration(
                        type = type,
                        allowMultiple = true,
                        showAdvanced = intent.showsAdvanced(),
                    )
                else -> RuntimeConfiguration(type = type, showAdvanced = intent.showsAdvanced())
            }
    }
}
