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

package com.android.filesapp.clients.shared.composables.fileview

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.composables.fileview.interaction.ItemIntent
import com.android.filesapp.clients.shared.composables.fileview.interaction.resolveClickIntent
import com.android.filesapp.clients.shared.input.KeyModifier
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ItemSelectionUtilsTest {

    @Test
    fun resolveClickIntent_returnsExpectedIntentForModifiersAndThumbnail() {
        // Verify Shift+Ctrl triggers RangeSelect for both regular items and thumbnails.
        assertThat(
                resolveClickIntent(setOf(KeyModifier.SHIFT, KeyModifier.CTRL), isThumbnail = false)
            )
            .isEqualTo(ItemIntent.RangeSelect)
        assertThat(
                resolveClickIntent(setOf(KeyModifier.SHIFT, KeyModifier.CTRL), isThumbnail = true)
            )
            .isEqualTo(ItemIntent.RangeSelect)

        // Verify Shift triggers ClearAndRangeSelect for both regular items and thumbnails.
        assertThat(resolveClickIntent(setOf(KeyModifier.SHIFT), isThumbnail = false))
            .isEqualTo(ItemIntent.ClearAndRangeSelect)
        assertThat(resolveClickIntent(setOf(KeyModifier.SHIFT), isThumbnail = true))
            .isEqualTo(ItemIntent.ClearAndRangeSelect)

        // Verify Ctrl triggers Toggle for both regular items and thumbnails.
        assertThat(resolveClickIntent(setOf(KeyModifier.CTRL), isThumbnail = false))
            .isEqualTo(ItemIntent.Toggle)
        assertThat(resolveClickIntent(setOf(KeyModifier.CTRL), isThumbnail = true))
            .isEqualTo(ItemIntent.Toggle)

        // Verify clicking without modifiers single selects on regular items and toggles on
        // thumbnails.
        assertThat(resolveClickIntent(emptySet(), isThumbnail = false))
            .isEqualTo(ItemIntent.SingleSelect)
        assertThat(resolveClickIntent(emptySet(), isThumbnail = true)).isEqualTo(ItemIntent.Toggle)
    }
}
