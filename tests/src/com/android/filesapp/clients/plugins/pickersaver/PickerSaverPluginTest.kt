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

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PickerSaverPluginTest {

    private val session = Session()

    @Test
    fun slotRegistrations_containsDesktopCancelAction() {
        val plugin = PickerSaverPlugin(session)

        val registration =
            plugin.slotRegistrations.find { it.type == SingleSlot.PickerFooterSecondaryAction }

        assertThat(registration).isNotNull()
    }

    @Test
    fun slotRegistrations_containsDesktopPrimaryAction() {
        val plugin = PickerSaverPlugin(session)

        val registration =
            plugin.slotRegistrations.find { it.type == SingleSlot.PickerFooterPrimaryAction }

        assertThat(registration).isNotNull()
    }

    @Test
    fun slotRegistrations_containsMobilePrimaryAction() {
        val plugin = PickerSaverPlugin(session)

        val registration =
            plugin.slotRegistrations.find { it.type == SingleSlot.PrimarySelectionBarAction }

        assertThat(registration).isNotNull()
    }

    @Test
    fun slotRegistrations_whenCreateDocument_providesMainContent() {
        session.initialize(RuntimeConfiguration(type = SessionType.CreateDocument))
        val plugin = PickerSaverPlugin(session)

        val registration =
            plugin.slotRegistrations.find { it.type == SingleSlot.PickerFooterMainContent }

        assertThat(registration).isNotNull()
        assertThat(registration?.content?.invoke()).isNotNull()
    }

    @Test
    fun slotRegistrations_whenNotCreateDocument_returnsNullMainContent() {
        session.initialize(RuntimeConfiguration(type = SessionType.OpenDocument))
        val plugin = PickerSaverPlugin(session)

        val registration =
            plugin.slotRegistrations.find { it.type == SingleSlot.PickerFooterMainContent }

        assertThat(registration).isNotNull()
        assertThat(registration?.content?.invoke()).isNull()
    }
}
