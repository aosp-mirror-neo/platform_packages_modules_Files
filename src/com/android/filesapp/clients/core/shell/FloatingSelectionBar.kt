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

package com.android.filesapp.clients.core.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.max
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.R
import com.android.filesapp.clients.shared.composables.FloatingActionBar
import com.android.filesapp.clients.shared.configuration.LocalRuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.plugin.LocalSlotRenderer
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.theme.spacing

/**
 * A selection-aware floating action bar that coordinates with the global selection state and
 * plugin-provided actions.
 *
 * This component observes the selection state and automatically shows or hides itself with
 * animations. It fetches primary and secondary actions from the [LocalSlotRenderer] and renders
 * them within a [FloatingActionBar].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoxScope.FloatingSelectionBar(modifier: Modifier = Modifier) {
    val selection = LocalSelection.current
    val selectionState by selection.state.collectAsStateWithLifecycle()
    val slotRenderer = LocalSlotRenderer.current
    val sheetState = LocalBottomSheetState.current
    val sessionType = LocalRuntimeConfiguration.current.type

    val isCreateDocument = sessionType == SessionType.CreateDocument
    val isOpenDocumentTree = sessionType == SessionType.OpenDocumentTree
    val isPersistentBar = isCreateDocument || isOpenDocumentTree

    val bottomCutoutPadding = WindowInsets.displayCutout.asPaddingValues().calculateBottomPadding()
    val totalBottomPadding =
        max(
            MaterialTheme.spacing.medium5 - bottomCutoutPadding,
            MaterialTheme.spacing.extraSmall6,
        ) + bottomCutoutPadding

    AnimatedVisibility(
        modifier =
            modifier
                .offset {
                    sheetState?.let {
                        try {
                            IntOffset(0, -it.requireOffset().toInt())
                        } catch (e: IllegalStateException) {
                            IntOffset.Zero
                        }
                    } ?: IntOffset.Zero
                }
                .align(Alignment.BottomCenter)
                .padding(bottom = totalBottomPadding)
                .padding(horizontal = MaterialTheme.spacing.small1)
                .fillMaxWidth(),
        visible = selectionState.items.isNotEmpty() || isPersistentBar,
        enter =
            slideInVertically(
                animationSpec = tween(durationMillis = 300),
                initialOffsetY = { it * 2 },
            ),
        exit =
            slideOutVertically(
                animationSpec = tween(durationMillis = 300),
                targetOffsetY = { it * 2 },
            ),
    ) {
        FloatingActionBar(
            mainContent = {
                if (isPersistentBar) {
                    slotRenderer.contentForSlot(SingleSlot.MainSelectionBarContent, maxItems = 1)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { selection.clear() }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.selection_bar_cancel),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text =
                                stringResource(R.string.selection_count, selectionState.items.size),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            primaryAction = {
                slotRenderer.contentForSlot(SingleSlot.PrimarySelectionBarAction, maxItems = 1)
            },
            secondaryAction = {
                slotRenderer.contentForSlot(SingleSlot.SecondarySelectionBarAction, maxItems = 1)
            },
        )
    }
}
