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

package com.android.filesapp.clients.plugins.suggestedfiles.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.suggestedfiles.SuggestedFilesViewModel
import com.android.filesapp.clients.shared.composables.FilesListSimple

/**
 * SuggestedFiles renders a list of suggested files in a simple list. FilesListSimple just displays
 * name and time since last modified.
 */
@Composable
fun SuggestedFiles(viewModel: SuggestedFilesViewModel = hiltViewModel()) {
    val items by viewModel.suggestedFiles.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
        Text(
            text = stringResource(R.string.suggested_files_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
        )
        FilesListSimple(items = items, onItemClick = { /* Handle click */ })
    }
}
