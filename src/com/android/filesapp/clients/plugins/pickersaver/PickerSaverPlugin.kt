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

import com.android.filesapp.clients.plugins.pickersaver.ui.CreateDocumentFileTextBox
import com.android.filesapp.clients.plugins.pickersaver.ui.DesktopCancelActionSlot
import com.android.filesapp.clients.plugins.pickersaver.ui.PrimaryActionButton
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.SessionType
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
class PickerSaverPlugin @Inject constructor(private val session: Session) : Plugin {
    override val id: String = "picker_saver_plugin"

    override val slotRegistrations =
        listOf(
            SlotRegistration(
                type = SingleSlot.PickerFooterSecondaryAction,
                content = {
                    PluginContent(
                        id = "picker_saver_cancel_action",
                        priority = Order.FIRST,
                        content = { DesktopCancelActionSlot() },
                    )
                },
            ),
            SlotRegistration(
                type = SingleSlot.PickerFooterPrimaryAction,
                content = {
                    PluginContent(
                        id = "picker_saver_primary_action",
                        priority = Order.FIRST,
                        content = { PrimaryActionButton() },
                    )
                },
            ),
            SlotRegistration(
                type = SingleSlot.PickerFooterMainContent,
                content = { createDocumentContent(id = "picker_saver_main_content") },
            ),
            SlotRegistration(
                type = SingleSlot.MainSelectionBarContent,
                content = { createDocumentContent(id = "picker_saver_mobile_main_content") },
            ),
            SlotRegistration(
                type = SingleSlot.PrimarySelectionBarAction,
                content = {
                    PluginContent(
                        id = "picker_saver_mobile_open_action",
                        priority = Order.FIRST,
                        content = { PrimaryActionButton() },
                    )
                },
            ),
        )

    private fun createDocumentContent(id: String): PluginContent? {
        return if (session.state.type == SessionType.CreateDocument) {
            PluginContent(
                id = id,
                priority = Order.FIRST,
                content = { CreateDocumentFileTextBox() },
            )
        } else {
            null
        }
    }
}
