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

package com.android.filesapp.clients.shared.composables.adaptablefilelist.column

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.filesapp.R
import com.android.filesapp.clients.shared.input.MouseInputHandler
import com.android.filesapp.clients.shared.input.TouchInputHandler
import com.android.filesapp.clients.shared.input.pointerGestures
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.shared.Column

/**
 * ColumnHeader renders the header row for the column layout. Each column is clickable to trigger
 * sorting updates via the [onColumnHeaderClicked] callback.
 */
@Composable
fun ColumnHeader(onColumnHeaderClicked: (Column) -> Unit, modifier: Modifier = Modifier) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(MaterialTheme.colorScheme.surfaceBright),
        ) {
            Row(modifier = Modifier.weight(2f), verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(MaterialTheme.spacing.small1))

                HeaderCell(
                    text = stringResource(R.string.column_name),
                    onSortClick = { onColumnHeaderClicked(Column.NAME) },
                    modifier = Modifier.weight(1f),
                )
            }
            HeaderCell(
                text = stringResource(R.string.column_type),
                onSortClick = { onColumnHeaderClicked(Column.TYPE) },
                modifier = Modifier.weight(1f),
            )
            HeaderCell(
                text = stringResource(R.string.column_size),
                onSortClick = { onColumnHeaderClicked(Column.SIZE) },
                modifier = Modifier.weight(1f),
            )
            HeaderCell(
                text = stringResource(R.string.column_modified),
                onSortClick = { onColumnHeaderClicked(Column.MODIFIED) },
                modifier = Modifier.weight(1f),
            )
        }
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.surfaceContainer)
    }
}

@Composable
private fun HeaderCell(text: String, onSortClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .pointerGestures(
                    touch = TouchInputHandler(onTap = onSortClick),
                    mouse = MouseInputHandler(onSingleClick = onSortClick),
                )
                .padding(vertical = MaterialTheme.spacing.extraSmall4)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
