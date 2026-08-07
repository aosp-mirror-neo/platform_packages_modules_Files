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

package com.android.filesapp.clients.plugins.pickersaver.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.pickersaver.PickerSaverViewModel
import com.android.filesapp.clients.shared.configuration.LocalRuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.ui.obtainViewModel

@Composable
fun DesktopCancelActionSlot(viewModel: PickerSaverViewModel = obtainViewModel()) {
    FilledTonalButton(onClick = viewModel::onSecondaryActionClick) {
        Text(stringResource(id = R.string.dialog_cancel_button))
    }
}

@Composable
fun PrimaryActionButton(viewModel: PickerSaverViewModel = obtainViewModel()) {
    val isEnabled by viewModel.isPrimaryActionEnabled.collectAsStateWithLifecycle()
    val textResId =
        when (LocalRuntimeConfiguration.current.type) {
            SessionType.CreateDocument -> R.string.save_button
            SessionType.OpenDocumentTree -> R.string.select_folder_button
            else -> R.string.open_button
        }
    Button(onClick = viewModel::onPrimaryActionClick, enabled = isEnabled) {
        Text(stringResource(id = textResId))
    }
}

/** Text box for entering a file name when creating a document. */
@Composable
fun CreateDocumentFileTextBox(viewModel: PickerSaverViewModel = obtainViewModel()) {

    val fileName by viewModel.fileName.collectAsStateWithLifecycle()
    val fileNameError by viewModel.fileNameError.collectAsStateWithLifecycle()

    // TODO(b/542393798): Need to update this style to match the spec.
    TextField(
        value = fileName,
        onValueChange = viewModel::setFileName,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(id = R.string.file_name_label)) },
        isError = fileNameError != null,
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                errorContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        supportingText = { fileNameError?.let { Text(stringResource(id = it)) } },
    )
}
