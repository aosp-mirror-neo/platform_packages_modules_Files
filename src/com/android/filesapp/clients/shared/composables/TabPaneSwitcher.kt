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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.filesapp.clients.shared.theme.sizes
import com.android.filesapp.clients.shared.theme.spacing

/**
 * A pane switcher for mobile that allows switching between multiple main views.
 *
 * The switcher renders an arbitrary number of items, distributing available horizontal space evenly
 * between them.
 *
 * @param modifier The [Modifier] to apply to the switcher.
 * @param content The composable content to render in the switcher. This is typically a list of
 *   [TabButton]s.
 */
@Composable
fun TabPaneSwitcher(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(MaterialTheme.sizes.medium4)
                .padding(
                    horizontal = MaterialTheme.spacing.extraSmall6,
                    vertical = MaterialTheme.spacing.extraSmall3,
                ),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall4),
    ) {
        content()
    }
}
