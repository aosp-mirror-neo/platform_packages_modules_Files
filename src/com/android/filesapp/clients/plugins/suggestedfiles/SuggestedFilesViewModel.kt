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

package com.android.filesapp.clients.plugins.suggestedfiles

import androidx.lifecycle.ViewModel
import com.android.filesapp.shared.File
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.Root
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * SuggestedFilesViewModel currently uses a hard-coded list of files. In the future it will use
 * external sources to get a list of suggested files to be rendered in homepage.
 */
@HiltViewModel
class SuggestedFilesViewModel @Inject constructor() : ViewModel() {

    private val placeholderRoot =
        Root(
            id = ItemId("suggested", "root", 0),
            displayName = "Suggested",
            totalBytes = 0,
            availableBytes = 0,
        )

    private val _suggestedFiles =
        MutableStateFlow<List<Item>>(
            listOf(
                File(
                    id = ItemId("mock_source", "suggested_1", 0),
                    displayName = "Project Proposal.docx",
                    parent = placeholderRoot,
                    mimeType =
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    size = 1024 * 25,
                    lastModifiedMs = System.currentTimeMillis() - 1000 * 8 * 60,
                ),
                File(
                    id = ItemId("mock_source", "suggested_2", 0),
                    displayName = "Budget 2026.xlsx",
                    parent = placeholderRoot,
                    mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    size = 1024 * 15,
                    lastModifiedMs = System.currentTimeMillis() - 1000 * 60 * 60 * 5,
                ),
                File(
                    id = ItemId("mock_source", "suggested_3", 0),
                    displayName = "Presentation.pptx",
                    parent = placeholderRoot,
                    mimeType =
                        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                    size = 1024 * 5000,
                    lastModifiedMs = System.currentTimeMillis() - 1000 * 60 * 60 * 24,
                ),
            )
        )
    val suggestedFiles: StateFlow<List<Item>> = _suggestedFiles.asStateFlow()
}
