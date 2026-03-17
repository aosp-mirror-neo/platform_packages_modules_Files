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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.android.filesapp.shared.Item

/**
 * FilesListSimple displays a simple, non-scrollabe, list of files, just icon, name and time since
 * last modified. Being non-scrollabe allows it to be rendered in scrollable containers e.g.
 * homepage screen.
 */
@Composable
fun FilesListSimple(items: List<Item>, onItemClick: (Item) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        items.forEach { item ->
            Row(
                // This styles the row into a pill shape with padding both inside and outside.
                // The clickable area is limited to inside of the pill to make sure hover and
                // ripple effects look as expected.
                modifier =
                    Modifier
                        // Padding around the pill shape.
                        .padding(horizontal = 12.dp)
                        .fillMaxWidth()
                        // Clip ripple and background to create a pill shape.
                        .clip(RoundedCornerShape(50))
                        .clickable { onItemClick(item) }
                        // Padding inside the pill shape.
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(imageVector = item.Icon(), contentDescription = null, tint = item.IconTint())
                Text(text = item.displayName, modifier = Modifier.padding(start = 16.dp).weight(1f))
                Text(
                    text = item.FormattedTimeSinceLastModified(),
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(end = 16.dp),
                )
            }
        }
    }
}
