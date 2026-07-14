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

package com.android.filesapp.clients.plugins.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.android.filesapp.R
import com.android.filesapp.clients.shared.theme.spacing

/**
 * A component that displays a row of filter chips for search.
 *
 * @param onLocationClick Callback when the "Location" chip is clicked.
 * @param onTypeClick Callback when the "Type" chip is clicked.
 * @param onModifiedClick Callback when the "Last modified" chip is clicked.
 * @param modifier The modifier to be applied to the row.
 */
@Composable
fun SearchFilterChips(
    onLocationClick: () -> Unit,
    onTypeClick: () -> Unit,
    onModifiedClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = MaterialTheme.spacing
    Row(
        modifier = modifier.padding(horizontal = spacing.small1),
        horizontalArrangement = Arrangement.spacedBy(spacing.extraSmall4),
    ) {
        FilterChip(
            selected = false,
            onClick = onLocationClick,
            label = { Text(stringResource(R.string.search_filter_location)) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
        )
        FilterChip(
            selected = false,
            onClick = onTypeClick,
            label = { Text(stringResource(R.string.search_filter_type)) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
        )
        FilterChip(
            selected = false,
            onClick = onModifiedClick,
            label = { Text(stringResource(R.string.search_filter_modified)) },
            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
        )
    }
}
