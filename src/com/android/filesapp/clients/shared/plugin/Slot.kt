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

package com.android.filesapp.clients.shared.plugin

sealed interface Slot

sealed class SingleSlot : Slot {
    /** Item that appears in the title slot of the top bar. */
    data object PrimaryTopBarSlot : SingleSlot()

    /** Item that appears only in the large screen layout in the secondary slot of the top bar. */
    data object SecondaryTopBarSlot : SingleSlot()

    /** Item that appears in the main content area. */
    data object MainContent : SingleSlot()

    /** Item that appears in the bottom bar. */
    data object BottomBar : SingleSlot()

    /** Item that appears as a dialog. */
    data object DialogContent : SingleSlot()

    /** Item that appears as a full-screen overlay. */
    data object OverlayContent : SingleSlot()

    /** Item that appears as a primary action in the selection bar. */
    data object PrimarySelectionBarAction : SingleSlot()

    /** Item that appears as a secondary action in the selection bar. */
    data object SecondarySelectionBarAction : SingleSlot()

    /**
     * Item that appears as the main content inside the floating selection bar (e.g. filename text
     * box).
     */
    data object MainSelectionBarContent : SingleSlot()

    /** Item that appears as a primary action in the picker footer. */
    data object PickerFooterPrimaryAction : SingleSlot()

    /** Item that appears as a secondary action in the picker footer. */
    data object PickerFooterSecondaryAction : SingleSlot()

    /** Item that appears as the main content in the picker footer (e.g. filename text box). */
    data object PickerFooterMainContent : SingleSlot()

    /** Item that appears as the navigation icon in the top bar. */
    data object TopBarNavigationIconSlot : SingleSlot()
}

sealed class MultiSlot : Slot {
    /** Items that appears in the modal sidebar, drawer and nav rail. */
    data object SidebarItems : MultiSlot()

    /** Items that appears in the action slot of the top bar. */
    data object TopBarActionItemsSlot : MultiSlot()

    /** Item that appears in the overflow menu of the top bar. */
    data object TopBarOverflowMenuItemsSlot : MultiSlot()

    /** Items that represent tabs for navigating to children. */
    data object TabGroupItems : MultiSlot()
}
