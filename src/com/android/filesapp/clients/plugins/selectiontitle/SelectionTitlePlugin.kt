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

package com.android.filesapp.clients.plugins.selectiontitle

import android.icu.text.MessageFormat
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.R
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import javax.inject.Inject

/**
 * SelectionTitlePlugin is responsible for showing the current location as well as the current
 * selection. The primary logic in this plugin is related to handling the selection and deselection
 * of items, the title is simply the fallback when nothing is currently selected.
 */
class SelectionTitlePlugin @Inject constructor() : Plugin {
    override val id: String = "selection_title_plugin"

    override val isEnabled: Boolean = true

    override val slotRegistrations =
        listOf(
            SlotRegistration(
                type = SingleSlot.PRIMARY_TOP_BAR_SLOT,
                content = {
                    PluginContent(
                        id = "selection_title",
                        priority = Order.FIRST,
                        content = { SelectionTitle() },
                    )
                },
            )
        )
}

/**
 * A Composable entry point that connects the plugin's UI to its backing ViewModel. It observes the
 * title state in a lifecycle-aware manner to ensure updates only occur while the component is
 * active.
 */
@Composable
private fun SelectionTitle(viewModel: SelectionTitleViewModel = hiltViewModel()) {
    val count by viewModel.selectionCount.collectAsStateWithLifecycle()
    SelectionTitleContent(count)
}

/** A stateless component that renders the title based on the provided selection count. */
@Composable
fun SelectionTitleContent(count: Int) {
    val title =
        if (count == 0) {
            stringResource(R.string.app_label)
        } else {
            val pattern = stringResource(R.string.selection_title)
            MessageFormat.format(pattern, mapOf("count" to count))
        }
    Text(title)
}
