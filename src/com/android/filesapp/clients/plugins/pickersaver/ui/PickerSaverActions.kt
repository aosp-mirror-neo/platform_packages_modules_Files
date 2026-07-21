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

import androidx.annotation.StringRes
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.pickersaver.PickerSaverViewModel
import com.android.filesapp.clients.shared.ui.obtainViewModel

@Composable
fun DesktopCancelActionSlot(viewModel: PickerSaverViewModel = obtainViewModel()) {
    FilledTonalButton(onClick = viewModel::onSecondaryActionClick) {
        Text(stringResource(id = R.string.dialog_cancel_button))
    }
}

@Composable
fun PrimaryActionButton(
    @StringRes textResId: Int,
    viewModel: PickerSaverViewModel = obtainViewModel(),
) {
    val isEnabled by viewModel.isPrimaryActionEnabled.collectAsStateWithLifecycle()

    Button(onClick = viewModel::onPrimaryActionClick, enabled = isEnabled) {
        Text(stringResource(id = textResId))
    }
}
