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

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.composables.fileview.interaction.ItemIntent
import com.android.filesapp.clients.shared.composables.fileview.interaction.resolveClickIntent
import com.android.filesapp.clients.shared.input.KeyModifier
import com.android.filesapp.clients.shared.selection.SelectionImpl
import com.android.filesapp.shared.Item
import com.android.filesapp.tests.helpers.createTestFile
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ItemSelectionUtilsTest {
    @get:Rule val composeTestRule = createComposeRule()

    @Test
    fun rememberItemIntentHandler_updatesLead_onEveryIntent() {
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")
        val item3 = createTestFile("item3")
        val item4 = createTestFile("item4")
        val item5 = createTestFile("item5")
        val item6 = createTestFile("item6")
        val navigationState = mutableStateOf(NavigationState())
        val selection = SelectionImpl<Item>()
        lateinit var handler: (Item, ItemIntent) -> Unit

        composeTestRule.setContent {
            handler =
                rememberItemIntentHandler(
                    selection = selection,
                    navigationState = navigationState,
                    onActivate = {},
                    getItemsInRange = { _, _ -> emptySet() },
                )
        }

        assertThat(navigationState.value.lead).isNull()

        handler(item1, ItemIntent.SingleSelect)
        assertThat(navigationState.value.lead).isEqualTo(item1.id)

        handler(item2, ItemIntent.Toggle)
        assertThat(navigationState.value.lead).isEqualTo(item2.id)

        handler(item3, ItemIntent.Activate)
        assertThat(navigationState.value.lead).isEqualTo(item3.id)

        handler(item4, ItemIntent.MoveAnchorWithoutSelecting)
        assertThat(navigationState.value.lead).isEqualTo(item4.id)

        handler(item5, ItemIntent.RangeSelect)
        assertThat(navigationState.value.lead).isEqualTo(item5.id)

        handler(item6, ItemIntent.ClearAndRangeSelect)
        assertThat(navigationState.value.lead).isEqualTo(item6.id)

        // An intent on the same item keeps the lead.
        handler(item6, ItemIntent.Toggle)
        assertThat(navigationState.value.lead).isEqualTo(item6.id)
    }

    @Test
    fun rememberItemIntentHandler_updatesAnchorOnNonRangeIntents_preservesAnchorOnRangeIntents() {
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")
        val item3 = createTestFile("item3")
        val item4 = createTestFile("item4")
        val item5 = createTestFile("item5")
        val navigationState = mutableStateOf(NavigationState())
        val selection = SelectionImpl<Item>()
        lateinit var handler: (Item, ItemIntent) -> Unit

        composeTestRule.setContent {
            handler =
                rememberItemIntentHandler(
                    selection = selection,
                    navigationState = navigationState,
                    onActivate = {},
                    getItemsInRange = { _, _ -> emptySet() },
                )
        }

        assertThat(navigationState.value.anchor).isNull()

        // Non-range intent SingleSelect updates anchor.
        handler(item1, ItemIntent.SingleSelect)
        assertThat(navigationState.value.anchor).isEqualTo(item1.id)

        // Non-range intent Toggle updates anchor.
        handler(item2, ItemIntent.Toggle)
        assertThat(navigationState.value.anchor).isEqualTo(item2.id)

        // Non-range intent MoveAnchorWithoutSelecting updates anchor.
        handler(item3, ItemIntent.MoveAnchorWithoutSelecting)
        assertThat(navigationState.value.anchor).isEqualTo(item3.id)

        // RangeSelect preserves the existing anchor.
        handler(item4, ItemIntent.RangeSelect)
        assertThat(navigationState.value.anchor).isEqualTo(item3.id)

        // ClearAndRangeSelect preserves the existing anchor.
        handler(item5, ItemIntent.ClearAndRangeSelect)
        assertThat(navigationState.value.anchor).isEqualTo(item3.id)
    }

    @Test
    fun rememberItemIntentHandler_toggle_setsIsAnchorDeselectedWhenToggledOff() {
        val item1 = createTestFile("item1")
        val navigationState = mutableStateOf(NavigationState())
        val selection = SelectionImpl<Item>()
        lateinit var handler: (Item, ItemIntent) -> Unit

        composeTestRule.setContent {
            handler =
                rememberItemIntentHandler(
                    selection = selection,
                    navigationState = navigationState,
                    onActivate = {},
                    getItemsInRange = { _, _ -> emptySet() },
                )
        }

        // Toggling an unselected item selects it: isAnchorDeselected remains false.
        handler(item1, ItemIntent.Toggle)
        assertThat(selection.isSelected(item1)).isTrue()
        assertThat(navigationState.value.anchor).isEqualTo(item1.id)
        assertThat(navigationState.value.isAnchorDeselected).isFalse()

        // Toggling the selected item deselects it: isAnchorDeselected becomes true.
        handler(item1, ItemIntent.Toggle)
        assertThat(selection.isSelected(item1)).isFalse()
        assertThat(navigationState.value.anchor).isEqualTo(item1.id)
        assertThat(navigationState.value.isAnchorDeselected).isTrue()

        // Toggling the selected again item selects it: isAnchorDeselected becomes false.
        handler(item1, ItemIntent.Toggle)
        assertThat(selection.isSelected(item1)).isTrue()
        assertThat(navigationState.value.anchor).isEqualTo(item1.id)
        assertThat(navigationState.value.isAnchorDeselected).isFalse()

        // SingleSelect on another item resets anchor and isAnchorDeselected.
        val item2 = createTestFile("item2")
        handler(item2, ItemIntent.SingleSelect)
        assertThat(navigationState.value.anchor).isEqualTo(item2.id)
        assertThat(navigationState.value.isAnchorDeselected).isFalse()
    }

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
