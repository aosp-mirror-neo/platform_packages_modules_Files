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

package com.android.filesapp.clients.plugins.userswitch.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.plugins.userswitch.UserSwitchViewModel
import com.android.filesapp.clients.shared.ui.obtainViewModel

/**
 * A plugin slot that renders the profile unavailable dialog.
 *
 * This composable connects the [UserSwitchViewModel] to the stateless [ProfileUnavailableDialog].
 */
@Composable
fun ProfileUnavailableDialogSlot(viewModel: UserSwitchViewModel = obtainViewModel()) {
    val state by viewModel.errorDialogState.collectAsStateWithLifecycle()

    state?.let {
        ProfileUnavailableDialog(
            title = it.title,
            message = it.message,
            onDismiss = { viewModel.dismissDialog() },
        )
    }
}

/**
 * A stateless dialog that informs the user that a selected profile is unavailable.
 *
 * @param title The title text to display in the dialog.
 * @param message The body text to display in the dialog.
 * @param onDismiss A callback invoked when the user dismisses the dialog.
 */
@Composable
fun ProfileUnavailableDialog(title: String, message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) }
        },
        title = { Text(title) },
        text = { Text(message) },
    )
}
