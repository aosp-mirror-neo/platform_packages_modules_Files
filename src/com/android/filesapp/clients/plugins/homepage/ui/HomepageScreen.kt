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

package com.android.filesapp.clients.plugins.homepage.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.plugin.LocalSlotRenderer
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.ui.LocalWindowSizeClass

/**
 * HomepageScreen renders a homepage with slots for other plugins. It provides two
 * [HOMEPAGE_HORIZONTAL_SLOT]s and two [HOMEPAGE_NARROW_COLUMN_SLOT]s. On desktop, the two
 * [HOMEPAGE_NARROW_COLUMN_SLOT]s are arranged horizontally but if only a single
 * [HOMEPAGE_NARROW_COLUMN_SLOT] is registered, a [HOMEPAGE_WIDE_COLUMN_SLOT] is rendered instead.
 */
@Composable
fun HomepageScreen() {
    val slotRenderer = LocalSlotRenderer.current
    val widthSizeClass = LocalWindowSizeClass.current.widthSizeClass
    val horizontalItems =
        slotRenderer.generateContentForSlot(MultiSlot.HOMEPAGE_HORIZONTAL_SLOT, maxItems = 2)
    val columnItems =
        slotRenderer.generateContentForSlot(MultiSlot.HOMEPAGE_NARROW_COLUMN_SLOT, maxItems = 2)

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        horizontalItems.forEach { item ->
            item.content()
            Spacer(modifier = Modifier.height(16.dp))
        }

        if (widthSizeClass == WindowWidthSizeClass.Expanded) {
            // We need 2 columns, otherwise 1 narrow column on its own looks weird.
            if (columnItems.size == 2) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    columnItems.forEach { item ->
                        Column(modifier = Modifier.weight(1f)) { item.content() }
                    }
                }
            } else {
                slotRenderer.contentForSlot(SingleSlot.HOMEPAGE_WIDE_COLUMN_SLOT, maxItems = 1)
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                columnItems.forEach { item -> item.content() }
            }
        }
    }
}
