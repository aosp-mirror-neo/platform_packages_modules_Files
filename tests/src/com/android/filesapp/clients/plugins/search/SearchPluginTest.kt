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

package com.android.filesapp.clients.plugins.search

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.tests.extensions.SlotRequirement
import com.android.filesapp.tests.extensions.containsRequiredSlots
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SearchPluginTest {

    @Test
    fun slotRegistrations_containsAllRequiredSlots() {
        val plugin = SearchPlugin()
        val registrations = plugin.slotRegistrations

        assertThat(registrations)
            .containsRequiredSlots(
                SlotRequirement(SingleSlot.PrimaryTopBarSlot, Route.Home::class),
                SlotRequirement(SingleSlot.PrimaryTopBarSlot, Route.Search::class),
                SlotRequirement(SingleSlot.TopBarNavigationIconSlot, Route.Search::class),
                SlotRequirement(SingleSlot.MainContent, Route.Search::class),
            )
    }
}
