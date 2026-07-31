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

package com.android.filesapp.shared.capability

import com.google.common.truth.Truth.assertThat
import java.lang.reflect.Modifier
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class CapabilityTest {

    @Test
    fun testCapabilityMasksAreUniqueAndSingleBit() {
        val capabilityFields =
            Capability::class.java.declaredFields.filter {
                Modifier.isStatic(it.modifiers) && it.type == Capability::class.java
            }

        assertThat(capabilityFields).isNotEmpty()

        val seenMasks = mutableSetOf<Long>()

        for (field in capabilityFields) {
            field.isAccessible = true
            val cap = field.get(null) as Capability<*>

            if (cap === Capability.NONE) {
                assertThat(cap.mask).isEqualTo(0L)
                continue
            }

            val mask = cap.mask

            // Must be greater than 0 explicitly.
            assertThat(mask).isGreaterThan(0L)

            // Must be a precise power of 2 (only one bit set).
            assertThat(mask and (mask - 1L)).isEqualTo(0L)

            // Must be completely unique (no collisions with other capabilities).
            assertThat(seenMasks).doesNotContain(mask)
            seenMasks.add(mask)
        }

        // Ensure there are absolutely no gaps/holes in the assigned bits to guarantee we are as
        // bit-efficient as possible when assigning capabilities, preventing any wasted capacity
        // inside the Long bitmask.
        val combinedMask = seenMasks.reduce { acc, mask -> acc or mask }
        val expectedCombinedMask = (1L shl seenMasks.size) - 1L

        assertThat(combinedMask).isEqualTo(expectedCombinedMask)
    }
}
