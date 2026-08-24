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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.pickersaver.PickerSaverViewModel
import com.android.filesapp.clients.shared.configuration.LocalRuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.theme.radii
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.clients.shared.ui.obtainViewModel

/**
 * Renders the secondary Cancel action button for a picker or saver session in the desktop footer.
 */
@Composable
fun DesktopCancelActionSlot(viewModel: PickerSaverViewModel = obtainViewModel()) {
    FilledTonalButton(
        onClick = viewModel::onSecondaryActionClick,
        modifier = Modifier.height(40.dp),
        contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.small1),
    ) {
        Text(
            text = stringResource(id = R.string.dialog_cancel_button),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** Renders the primary action button for a picker or saver session. */
@Composable
fun PrimaryActionButton(viewModel: PickerSaverViewModel = obtainViewModel()) {
    val isEnabled by viewModel.isPrimaryActionEnabled.collectAsStateWithLifecycle()
    val textResId =
        when (LocalRuntimeConfiguration.current.type) {
            SessionType.CreateDocument -> R.string.save_button
            SessionType.OpenDocumentTree -> R.string.select_folder_button
            else -> R.string.open_button
        }
    Button(
        onClick = viewModel::onPrimaryActionClick,
        enabled = isEnabled,
        modifier = Modifier.height(40.dp),
        contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.small1),
    ) {
        Text(text = stringResource(id = textResId), style = MaterialTheme.typography.labelLarge)
    }
}

/** Text box for entering a file name when creating a document in the desktop footer. */
@Composable
fun CreateDocumentFileTextBox(
    viewModel: PickerSaverViewModel = obtainViewModel(),
    modifier: Modifier = Modifier,
) {
    val fileName by viewModel.fileName.collectAsStateWithLifecycle()
    val fileNameError by viewModel.fileNameError.collectAsStateWithLifecycle()
    val spacing = MaterialTheme.spacing
    val isError = fileNameError != null

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(MaterialTheme.radii.medium),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = if (isError) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null,
            modifier = Modifier.fillMaxWidth().height(44.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = spacing.extraSmall4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.extraSmall2),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                BasicTextField(
                    value = fileName,
                    onValueChange = viewModel::setFileName,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle =
                        MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                    cursorBrush =
                        SolidColor(
                            if (isError) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        ),
                )
            }
        }

        fileNameError?.let { errorResId ->
            Text(
                text = stringResource(id = errorResId),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = spacing.small1, top = spacing.extraSmall2),
            )
        }
    }
}
