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

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.android.filesapp.R
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Route.DialogRoute.PreviewDialog

/** An icon button that triggers the Preview Dialog from the top bar on Desktop. */
@Composable
fun PreviewTopBarActionButton(modifier: Modifier = Modifier) {
    val navigator = LocalNavigator.current

    IconButton(onClick = { navigator.navigate(PreviewDialog) }, modifier = modifier) {
        Icon(
            imageVector = Icons.Outlined.Visibility,
            contentDescription = stringResource(R.string.preview_button_label),
        )
    }
}
