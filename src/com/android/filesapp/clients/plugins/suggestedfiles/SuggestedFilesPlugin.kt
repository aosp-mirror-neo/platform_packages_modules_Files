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

package com.android.filesapp.clients.plugins.suggestedfiles

import com.android.filesapp.clients.plugins.suggestedfiles.ui.SuggestedFiles
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.MultiSlotRegistration
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import javax.inject.Inject
import kotlinx.coroutines.flow.flowOf

/** SuggestedFilesPlugin displays a list of suggested files in the homepage. */
class SuggestedFilesPlugin @Inject constructor() : Plugin {
    override val id: String = "suggested_files_plugin"
    override val isEnabled: Boolean = true

    override val multiSlotRegistrations =
        listOf(
            MultiSlotRegistration(
                type = MultiSlot.HOMEPAGE_NARROW_COLUMN_SLOT,
                produceContent = {
                    flowOf(
                        listOf(
                            PluginContent(
                                id = "suggested_files",
                                priority = Order.FIRST,
                                content = { SuggestedFiles() },
                            )
                        )
                    )
                },
            )
        )
}
