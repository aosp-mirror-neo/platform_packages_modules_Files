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

package com.android.filesapp.clients.shared.composables

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow

/**
 * Standardized title text component for top app bars across the application.
 *
 * @param title The text to display as the app bar title.
 * @param modifier The [Modifier] applied to the [Text] component.
 */
@Composable
fun AppBarTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * Standardized title text component for top app bars using a string resource ID.
 *
 * @param titleResId The string resource ID for the title text.
 * @param modifier The [Modifier] applied to the [Text] component.
 */
@Composable
fun AppBarTitle(@StringRes titleResId: Int, modifier: Modifier = Modifier) {
    AppBarTitle(title = stringResource(titleResId), modifier = modifier)
}
