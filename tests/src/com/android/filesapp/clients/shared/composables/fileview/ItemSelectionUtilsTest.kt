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

import androidx.compose.runtime.State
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
    fun rememberItemIntentHandler_updatesLead_exceptForActivate() {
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
                    items = listOf(item1, item2, item3, item4, item5, item6),
                )
        }

        assertThat(navigationState.value.lead).isNull()

        handler(item1, ItemIntent.SingleSelect)
        assertThat(navigationState.value.lead).isEqualTo(item1.id)

        handler(item2, ItemIntent.Toggle)
        assertThat(navigationState.value.lead).isEqualTo(item2.id)

        handler(item3, ItemIntent.MoveAnchorWithoutSelecting)
        assertThat(navigationState.value.lead).isEqualTo(item3.id)

        handler(item4, ItemIntent.RangeSelect())
        assertThat(navigationState.value.lead).isEqualTo(item4.id)

        handler(item5, ItemIntent.ClearAndRangeSelect)
        assertThat(navigationState.value.lead).isEqualTo(item5.id)

        // An intent on the same item keeps the lead.
        handler(item5, ItemIntent.Toggle)
        assertThat(navigationState.value.lead).isEqualTo(item5.id)

        // Activate and ActivateSelection do not change the lead.
        handler(item6, ItemIntent.Activate)
        assertThat(navigationState.value.lead).isEqualTo(item5.id)

        handler(item6, ItemIntent.ActivateSelection)
        assertThat(navigationState.value.lead).isEqualTo(item5.id)
    }

    @Test
    fun rememberItemIntentHandler_focusRingVisibility_updatedByIntents() {
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")
        val item3 = createTestFile("item3")
        val navigationState = mutableStateOf(NavigationState())
        val selection = SelectionImpl<Item>()
        lateinit var handler: (Item, ItemIntent) -> Unit

        composeTestRule.setContent {
            handler =
                rememberItemIntentHandler(
                    selection = selection,
                    navigationState = navigationState,
                    onActivate = {},
                    items = emptyList(),
                )
        }

        // MoveAnchorWithoutSelecting shows focus ring.
        handler(item1, ItemIntent.MoveAnchorWithoutSelecting)
        assertThat(navigationState.value.showLeadFocusRing).isTrue()

        // ClearFocusRing clears focus ring.
        handler(item1, ItemIntent.ClearFocusRing)
        assertThat(navigationState.value.showLeadFocusRing).isFalse()

        // RangeSelect with withFocusRing = true shows focus ring.
        handler(item1, ItemIntent.RangeSelect(withFocusRing = true))
        assertThat(navigationState.value.showLeadFocusRing).isTrue()

        // RangeSelect with withFocusRing = false clears focus ring.
        handler(item2, ItemIntent.RangeSelect(withFocusRing = false))
        assertThat(navigationState.value.showLeadFocusRing).isFalse()

        // MoveAnchorWithoutSelecting shows focus ring again.
        handler(item2, ItemIntent.MoveAnchorWithoutSelecting)
        assertThat(navigationState.value.showLeadFocusRing).isTrue()

        // SingleSelect clears focus ring.
        handler(item3, ItemIntent.SingleSelect)
        assertThat(navigationState.value.showLeadFocusRing).isFalse()

        // RangeSelect with withFocusRing = true shows focus ring again.
        handler(item3, ItemIntent.RangeSelect(withFocusRing = true))
        assertThat(navigationState.value.showLeadFocusRing).isTrue()

        // ClearAndRangeSelect clears focus ring.
        handler(item1, ItemIntent.ClearAndRangeSelect)
        assertThat(navigationState.value.showLeadFocusRing).isFalse()

        // MoveAnchorWithoutSelecting shows focus ring again.
        handler(item1, ItemIntent.MoveAnchorWithoutSelecting)
        assertThat(navigationState.value.showLeadFocusRing).isTrue()

        // Toggle clears focus ring.
        handler(item2, ItemIntent.Toggle)
        assertThat(navigationState.value.showLeadFocusRing).isFalse()

        // MoveAnchorWithoutSelecting shows focus ring again.
        handler(item2, ItemIntent.MoveAnchorWithoutSelecting)
        assertThat(navigationState.value.showLeadFocusRing).isTrue()
    }

    @Test
    fun rememberItemIntentHandler_activate_triggersOnActivate_withoutModifyingNavigationState() {
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")
        val navigationState = mutableStateOf(NavigationState())
        val selection = SelectionImpl<Item>()
        var activatedItem: Item? = null
        lateinit var handler: (Item, ItemIntent) -> Unit

        composeTestRule.setContent {
            handler =
                rememberItemIntentHandler(
                    selection = selection,
                    navigationState = navigationState,
                    onActivate = { activatedItem = it },
                    getItemsInRange = { _, _ -> emptySet() },
                )
        }

        handler(item1, ItemIntent.MoveAnchorWithoutSelecting)
        assertThat(navigationState.value.lead).isEqualTo(item1.id)
        assertThat(navigationState.value.anchor).isEqualTo(item1.id)
        assertThat(navigationState.value.showLeadFocusRing).isTrue()

        handler(item2, ItemIntent.Activate)

        assertThat(activatedItem).isEqualTo(item2)
        assertThat(navigationState.value.lead).isEqualTo(item1.id)
        assertThat(navigationState.value.anchor).isEqualTo(item1.id)
        assertThat(navigationState.value.showLeadFocusRing).isTrue()
    }

    @Test
    fun rememberItemIntentHandler_activateSelection_activatesLastSelectedItem_withoutModifyingNavigationState() {
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")
        val item3 = createTestFile("item3")
        val navigationState = mutableStateOf(NavigationState())
        val selection = SelectionImpl<Item>()
        var activatedItem: Item? = null
        lateinit var handler: (Item, ItemIntent) -> Unit

        composeTestRule.setContent {
            handler =
                rememberItemIntentHandler(
                    selection = selection,
                    navigationState = navigationState,
                    onActivate = { activatedItem = it },
                    getItemsInRange = { _, _ -> emptySet() },
                )
        }

        handler(item1, ItemIntent.Toggle)
        handler(item2, ItemIntent.Toggle)
        assertThat(navigationState.value.lead).isEqualTo(item2.id)
        assertThat(navigationState.value.anchor).isEqualTo(item2.id)

        handler(item3, ItemIntent.ActivateSelection)

        assertThat(activatedItem).isEqualTo(item2)
        assertThat(navigationState.value.lead).isEqualTo(item2.id)
        assertThat(navigationState.value.anchor).isEqualTo(item2.id)
        assertThat(navigationState.value.showLeadFocusRing).isFalse()
    }

    @Test
    fun rememberItemIntentHandler_activateSelection_whenNoSelection_doesNothing() {
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")
        val navigationState = mutableStateOf(NavigationState())
        val selection = SelectionImpl<Item>()
        var activatedItem: Item? = null
        lateinit var handler: (Item, ItemIntent) -> Unit

        composeTestRule.setContent {
            handler =
                rememberItemIntentHandler(
                    selection = selection,
                    navigationState = navigationState,
                    onActivate = { activatedItem = it },
                    getItemsInRange = { _, _ -> emptySet() },
                )
        }

        handler(item1, ItemIntent.MoveAnchorWithoutSelecting)
        assertThat(navigationState.value.lead).isEqualTo(item1.id)
        assertThat(navigationState.value.anchor).isEqualTo(item1.id)
        assertThat(navigationState.value.showLeadFocusRing).isTrue()

        handler(item2, ItemIntent.ActivateSelection)

        assertThat(activatedItem).isNull()
        assertThat(navigationState.value.lead).isEqualTo(item1.id)
        assertThat(navigationState.value.anchor).isEqualTo(item1.id)
        assertThat(navigationState.value.showLeadFocusRing).isTrue()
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
                    items = listOf(item1, item2, item3, item4, item5),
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
        handler(item4, ItemIntent.RangeSelect())
        assertThat(navigationState.value.anchor).isEqualTo(item3.id)

        // ClearAndRangeSelect preserves the existing anchor.
        handler(item5, ItemIntent.ClearAndRangeSelect)
        assertThat(navigationState.value.anchor).isEqualTo(item3.id)
    }

    @Test
    fun isItemInRange_returnsTrue_whenTargetIsWithinRange() {
        val item0 = createTestFile("item0")
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")
        val item3 = createTestFile("item3")
        val item4 = createTestFile("item4")
        val items = listOf(item0, item1, item2, item3, item4)

        // Downwards range (1 to 3): target 2 is inside.
        assertThat(isItemInRange(items, item1.id, item3.id, item2.id)).isTrue()

        // Upwards range (3 to 1): target 2 is inside.
        assertThat(isItemInRange(items, item3.id, item1.id, item2.id)).isTrue()

        // Target on start bookend.
        assertThat(isItemInRange(items, item1.id, item3.id, item1.id)).isTrue()

        // Target on end bookend.
        assertThat(isItemInRange(items, item1.id, item3.id, item3.id)).isTrue()

        // Target outside range (before start).
        assertThat(isItemInRange(items, item1.id, item3.id, item0.id)).isFalse()

        // Target outside range (after end).
        assertThat(isItemInRange(items, item1.id, item3.id, item4.id)).isFalse()

        // Null start / end / target / empty items returns false.
        assertThat(isItemInRange(items, null, item3.id, item2.id)).isFalse()
        assertThat(isItemInRange(items, item1.id, null, item2.id)).isFalse()
        assertThat(isItemInRange(items, item1.id, item3.id, null)).isFalse()
        assertThat(isItemInRange(emptyList(), item1.id, item3.id, item2.id)).isFalse()
    }

    @Test
    fun rememberItemIntentHandler_toggle_preservesAnchorAndDeselectionInsideRange_updatesAnchorOutsideRange() {
        val item0 = createTestFile("item0")
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")
        val item3 = createTestFile("item3")
        val item4 = createTestFile("item4")
        val items = listOf(item0, item1, item2, item3, item4)

        val navigationState = mutableStateOf(NavigationState())
        val selection = SelectionImpl<Item>()
        lateinit var handler: (Item, ItemIntent) -> Unit

        composeTestRule.setContent {
            handler =
                rememberItemIntentHandler(
                    selection = selection,
                    navigationState = navigationState,
                    onActivate = {},
                    items = items,
                )
        }

        // Establish range selection from item1 to item3: anchor = item1, lead = item3.
        handler(item1, ItemIntent.SingleSelect)
        handler(item3, ItemIntent.RangeSelect())
        assertThat(navigationState.value.anchor).isEqualTo(item1.id)
        assertThat(navigationState.value.lead).isEqualTo(item3.id)
        assertThat(navigationState.value.isAnchorDeselected).isFalse()

        // Toggle item2 (inside range 1..3): anchor remains item1, lead moves to item2.
        handler(item2, ItemIntent.Toggle)
        assertThat(navigationState.value.anchor).isEqualTo(item1.id)
        assertThat(navigationState.value.lead).isEqualTo(item2.id)
        assertThat(navigationState.value.isAnchorDeselected).isFalse()

        // Toggle item4 (outside range 1..2): anchor becomes item4, lead becomes item4.
        handler(item4, ItemIntent.Toggle)
        assertThat(navigationState.value.anchor).isEqualTo(item4.id)
        assertThat(navigationState.value.lead).isEqualTo(item4.id)
        assertThat(navigationState.value.isAnchorDeselected).isFalse()

        // Toggle item4 again to deselect: anchor becomes item4, isAnchorDeselected becomes true.
        handler(item4, ItemIntent.Toggle)
        assertThat(navigationState.value.anchor).isEqualTo(item4.id)
        assertThat(navigationState.value.lead).isEqualTo(item4.id)
        assertThat(navigationState.value.isAnchorDeselected).isTrue()
    }

    @Test
    fun rememberItemIntentHandler_rangeSelect_excludesDeselectedAnchor() {
        val item0 = createTestFile("item0")
        val item1 = createTestFile("item1")
        val item2 = createTestFile("item2")
        val items = listOf(item0, item1, item2)

        val navigationState = mutableStateOf(NavigationState())
        val selection = SelectionImpl<Item>()
        lateinit var handler: (Item, ItemIntent) -> Unit

        composeTestRule.setContent {
            handler =
                rememberItemIntentHandler(
                    selection = selection,
                    navigationState = navigationState,
                    onActivate = {},
                    items = items,
                )
        }

        // Select item1, then deselect it via Toggle (item1 becomes deselected anchor).
        handler(item1, ItemIntent.SingleSelect)
        handler(item1, ItemIntent.Toggle)
        assertThat(selection.state.value.items).isEmpty()
        assertThat(navigationState.value.anchor).isEqualTo(item1.id)
        assertThat(navigationState.value.isAnchorDeselected).isTrue()

        // RangeSelect down to item2 selects item2, excluding deselected anchor item1.
        handler(item2, ItemIntent.RangeSelect())
        assertThat(selection.state.value.items).containsExactly(item2)
        assertThat(navigationState.value.isAnchorDeselected).isTrue()
    }

    @Test
    fun resolveClickIntent_returnsExpectedIntentForModifiers() {
        // Verify Shift+Ctrl triggers RangeSelect.
        assertThat(resolveClickIntent(setOf(KeyModifier.SHIFT, KeyModifier.CTRL)))
            .isEqualTo(ItemIntent.RangeSelect())

        // Verify Shift triggers ClearAndRangeSelect.
        assertThat(resolveClickIntent(setOf(KeyModifier.SHIFT)))
            .isEqualTo(ItemIntent.ClearAndRangeSelect)

        // Verify Ctrl triggers Toggle.
        assertThat(resolveClickIntent(setOf(KeyModifier.CTRL))).isEqualTo(ItemIntent.Toggle)

        // Verify clicking without modifiers single selects.
        assertThat(resolveClickIntent(emptySet())).isEqualTo(ItemIntent.SingleSelect)
    }

    @Test
    fun rememberItemInteractionState_showsFocusRing_onlyWhenDesktopAndLeadWithFocusRingEnabled() {
        val item1 = createTestFile("item1")
        val selection = SelectionImpl<Item>()
        val navigationState =
            mutableStateOf(NavigationState(lead = item1.id, showLeadFocusRing = true))
        lateinit var stateDesktop: State<ItemInteractionState>
        lateinit var stateNonDesktop: State<ItemInteractionState>

        composeTestRule.setContent {
            stateDesktop =
                rememberItemInteractionState(
                    itemId = item1.id,
                    selection = selection,
                    navigationState = navigationState,
                    isDesktop = true,
                )
            stateNonDesktop =
                rememberItemInteractionState(
                    itemId = item1.id,
                    selection = selection,
                    navigationState = navigationState,
                    isDesktop = false,
                )
        }

        assertThat(stateDesktop.value.showFocusRing).isTrue()
        assertThat(stateNonDesktop.value.showFocusRing).isFalse()
    }
}
