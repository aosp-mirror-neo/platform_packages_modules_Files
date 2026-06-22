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

package com.android.filesapp.clients.plugins.preview.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.preview.PreviewViewModel
import com.android.filesapp.clients.shared.ui.obtainViewModel

/**
 * PreviewScreen renders the media preview content.
 *
 * It is completely state-hoisted, platform-agnostic, and decoupled from windowing concerns.
 */
@Composable
fun PreviewScreen(viewModel: PreviewViewModel = obtainViewModel(), modifier: Modifier = Modifier) {
    val activeItem by viewModel.previewedItem.collectAsStateWithLifecycle()
    val fileName = activeItem?.displayName ?: stringResource(R.string.no_file_selected)

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Box(contentAlignment = Alignment.TopCenter) {
            Text(
                text = fileName,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
