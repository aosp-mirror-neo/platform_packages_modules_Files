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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.plugin.LocalSlotRenderer
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.theme.spacing

/**
 * A footer component used in picker mode to display primary and secondary actions from the
 * [LocalSlotRenderer].
 *
 * This component is specific to the desktop shell.
 *
 * @param modifier The [Modifier] to apply to the footer.
 */
@Composable
fun DesktopPickerFooter(modifier: Modifier = Modifier) {
    val slotRenderer = LocalSlotRenderer.current
    val spacing = MaterialTheme.spacing
    // TODO(b/524406788): Hoist content check to PluginManager; for now, Picker mode assumes actions
    // exist.
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .defaultMinSize(minHeight = 64.dp)
                    .padding(
                        start = spacing.small1,
                        end = spacing.extraSmall4,
                        top = spacing.extraSmall4,
                        bottom = spacing.extraSmall4,
                    ),
            horizontalArrangement = Arrangement.spacedBy(spacing.extraSmall4, Alignment.End),
            verticalAlignment = Alignment.Top,
        ) {
            Row(modifier = Modifier.weight(1f)) {
                slotRenderer.contentForSlot(SingleSlot.PickerFooterMainContent, 1)
            }
            Row(
                modifier = Modifier.padding(top = spacing.extraSmall1),
                horizontalArrangement = Arrangement.spacedBy(spacing.extraSmall4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                slotRenderer.contentForSlot(SingleSlot.PickerFooterSecondaryAction, 1)
                slotRenderer.contentForSlot(SingleSlot.PickerFooterPrimaryAction, 1)
            }
        }
    }
}
