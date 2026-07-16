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

package com.android.filesapp.tests.extensions

import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.plugin.SingleSlot
import com.android.filesapp.clients.shared.plugin.SlotRegistration
import com.google.common.truth.Correspondence
import com.google.common.truth.IterableSubject
import kotlin.reflect.KClass

/** Represents a required slot and route combination for assertions. */
data class SlotRequirement(val type: SingleSlot, val route: KClass<out Route>)

private val registrationCorrespondence =
    Correspondence.from<SlotRegistration, SlotRequirement>(
        { actual, expected ->
            actual != null &&
                expected != null &&
                actual.type == expected.type &&
                actual.supportedRoutes?.contains(expected.route) == true
        },
        "matches slot type and supported route",
    )

/** Asserts that the iterable contains the specified slot and route combinations. */
fun IterableSubject.containsRequiredSlots(vararg requirements: SlotRequirement) {
    comparingElementsUsing(registrationCorrespondence)
        .containsAtLeastElementsIn(requirements.asList())
}
