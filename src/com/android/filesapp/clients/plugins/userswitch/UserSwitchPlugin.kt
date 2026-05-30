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

package com.android.filesapp.clients.plugins.userswitch

import com.android.filesapp.clients.plugins.userswitch.ui.ProfileUnavailableDialogSlot
import com.android.filesapp.clients.plugins.userswitch.ui.UserSwitchActionButton
import com.android.filesapp.clients.shared.navigation.Route.DialogRoute.ProfileUnavailable
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.MultiSlotRegistration
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * A plugin that provides a user profile switcher in the top bar.
 *
 * This plugin is only active when the application is in picker or saver modes.
 */
class UserSwitchPlugin @Inject constructor() : Plugin {

    override val id: String = "user_switch_plugin"

    override val slotRegistrations =
        listOf(
            SlotRegistration(
                type = SingleSlot.DialogContent,
                supportedRoutes = setOf(ProfileUnavailable::class),
                content = {
                    PluginContent(
                        id = "profile_unavailable_dialog",
                        priority = Order.FIRST,
                        content = { ProfileUnavailableDialogSlot() },
                    )
                },
            )
        )

    override val multiSlotRegistrations =
        listOf(
            MultiSlotRegistration(
                type = MultiSlot.TopBarActionItemsSlot,
                produceContent = ::produceTopBarContent,
            )
        )

    private fun produceTopBarContent(): Flow<List<PluginContent>> =
        flowOf(
            listOf(
                PluginContent(
                    id = "user_switch",
                    priority = Order(50),
                    content = { UserSwitchActionButton() },
                )
            )
        )
}
