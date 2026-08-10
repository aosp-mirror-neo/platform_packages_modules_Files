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

package com.android.filesapp.tests.helpers

import androidx.compose.material3.Text
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.clients.shared.plugin.Plugin
import com.android.filesapp.clients.shared.plugin.PluginContent
import com.android.filesapp.clients.shared.plugin.PluginSpec
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import dagger.Lazy

/** Convert [Plugin] to a [PluginSpec]. */
fun Plugin.toSpec(isEnabled: (RuntimeConfiguration) -> Boolean = { true }): PluginSpec =
    PluginSpec(id = this.id, isEnabled = isEnabled, lazyPlugin = Lazy { this })

/** Create a test single slot registration. */
fun createSingleSlotRegistration(type: SingleSlot, slotName: String): SlotRegistration {
    return SlotRegistration(
        type = type,
        content = {
            PluginContent(
                id = "test_$slotName",
                priority = Order.FIRST,
                content = { Text(slotName) },
            )
        },
    )
}
