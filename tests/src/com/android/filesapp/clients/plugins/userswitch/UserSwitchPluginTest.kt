/*
 * Copyright (C) 2026 The Android Open Source Project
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

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.navigation.Route.DialogRoute.ProfileUnavailable
import com.android.filesapp.clients.shared.plugin.MultiSlot
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UserSwitchPluginTest {

    @Test
    fun slotRegistrations_containsDialogContent() {
        val plugin = UserSwitchPlugin()

        val registration = plugin.slotRegistrations.first { it.type == SingleSlot.DialogContent }
        assertThat(registration).isNotNull()
        assertThat(registration.supportedRoutes).contains(ProfileUnavailable::class)
    }

    @Test
    fun multiSlotRegistrations_containsTopBarAction() {
        val plugin = UserSwitchPlugin()

        val registration =
            plugin.multiSlotRegistrations.first { it.type == MultiSlot.TopBarActionItemsSlot }
        assertThat(registration).isNotNull()
    }

    @Test
    fun produceContent_returnsUserSwitchAction() = runTest {
        val plugin = UserSwitchPlugin()
        val registration =
            plugin.multiSlotRegistrations.first { it.type == MultiSlot.TopBarActionItemsSlot }

        val content = registration.produceContent().first()
        assertThat(content).hasSize(1)
        assertThat(content[0].id).isEqualTo("user_switch")
    }
}
