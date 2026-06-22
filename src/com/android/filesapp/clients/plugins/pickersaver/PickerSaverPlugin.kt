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

package com.android.filesapp.clients.plugins.pickersaver

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.filesapp.R
import com.android.filesapp.clients.shared.configuration.SessionResult
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import javax.inject.Inject

/**
 * PickerSaverPlugin provides actions for finishing a picker or saver session.
 *
 * It registers a 'Cancel' action in the picker footer to allow users to dismiss the session.
 */
class PickerSaverPlugin @Inject constructor(private val sessionResult: SessionResult) : Plugin {
    override val id: String = "picker_saver_plugin"

    override val isEnabled: Boolean = true

    override val slotRegistrations =
        listOf(
            SlotRegistration(
                type = SingleSlot.PickerFooterSecondaryAction,
                content = {
                    PluginContent(
                        id = "picker_saver_cancel_action",
                        priority = Order.FIRST,
                        content = { CancelActionSlot(sessionResult) },
                    )
                },
            )
        )
}

@Composable
private fun CancelActionSlot(sessionResult: SessionResult) {
    TextButton(onClick = { sessionResult.cancel() }) {
        Text(stringResource(id = R.string.dialog_cancel_button))
    }
}
