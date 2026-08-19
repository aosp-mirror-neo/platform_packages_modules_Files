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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.input.MouseInputHandler
import com.android.filesapp.clients.shared.input.TouchInputHandler
import com.android.filesapp.clients.shared.input.pointerGestures
import com.android.filesapp.clients.shared.theme.radii
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.shared.Item

/** Breadcrumb displays the current path rendered as a list of clickable items. */
@Composable
fun Breadcrumb(items: List<Item>, onItemClick: (Item) -> Unit) {
    Column {
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.surfaceContainer)
        LazyRow(
            modifier =
                Modifier.padding(horizontal = MaterialTheme.spacing.small3)
                    .fillMaxWidth()
                    .testTag("Breadcrumb"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(items, key = { item -> item.id }) { item ->
                val isLastItem = items.last() == item
                Row(
                    modifier = Modifier.height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier =
                            Modifier.clip(RoundedCornerShape(MaterialTheme.radii.large1))
                                .pointerGestures(
                                    touch =
                                        TouchInputHandler(
                                            onTap = { if (!isLastItem) onItemClick(item) }
                                        ),
                                    mouse =
                                        MouseInputHandler(
                                            onSingleClick = { if (!isLastItem) onItemClick(item) }
                                        ),
                                )
                    ) {
                        Text(
                            modifier =
                                Modifier.padding(
                                    horizontal = MaterialTheme.spacing.extraSmall6,
                                    vertical = MaterialTheme.spacing.extraSmall3,
                                ),
                            text = item.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color =
                                if (isLastItem) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                        )
                    }

                    if (!isLastItem) {
                        Icon(
                            modifier =
                                Modifier.padding(horizontal = MaterialTheme.spacing.extraSmall2)
                                    .size(20.dp),
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = "",
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }
    }
}
