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

package com.android.filesapp.clients.plugins.delete

import androidx.compose.runtime.Composable
import com.android.filesapp.clients.plugins.delete.ui.DeleteActionButton
import com.android.filesapp.clients.plugins.delete.ui.DeleteConfirmationDialog
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Route.DialogRoute.Delete
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.MultiSlotRegistration
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.ui.obtainViewModel
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.CapabilityMatch
import javax.inject.Inject
import kotlinx.coroutines.flow.map

/**
 * DeletePlugin contributes the delete action to the top bar and the confirmation dialog when the
 * action is triggered.
 */
class DeletePlugin @Inject constructor(private val selection: Selection<Item>) : Plugin {
    override val id: String = "delete_plugin"

    override val slotRegistrations =
        listOf(
            SlotRegistration(
                type = SingleSlot.DialogContent,
                supportedRoutes = setOf(Delete::class),
                content = {
                    PluginContent(
                        id = "delete_confirmation_dialog",
                        priority = Order.FIRST,
                        content = { DeleteConfirmationDialogSlot() },
                    )
                },
            )
        )

    override val multiSlotRegistrations =
        listOf(
            MultiSlotRegistration(
                type = MultiSlot.TopBarActionItemsSlot,
                produceContent = {
                    selection.match(Capability.DELETABLE).map { match ->
                        if (match is CapabilityMatch.Match) {
                            listOf(
                                PluginContent(
                                    id = "delete_action",
                                    priority = Order.FIRST,
                                    content = { DeleteActionButtonSlot() },
                                )
                            )
                        } else {
                            emptyList()
                        }
                    }
                },
            )
        )
}

@Composable
private fun DeleteActionButtonSlot() {
    val navigator = LocalNavigator.current
    DeleteActionButton(onClick = { navigator.navigate(Delete) })
}

@Composable
private fun DeleteConfirmationDialogSlot(viewModel: DeleteViewModel = obtainViewModel()) {
    val navigator = LocalNavigator.current
    DeleteConfirmationDialog(
        onConfirm = { viewModel.executeDelete() },
        onDismiss = { navigator.navigateUp() },
    )
}
