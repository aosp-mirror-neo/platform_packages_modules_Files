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

package com.android.filesapp.shared.plugin

sealed interface Slot

sealed class SingleSlot : Slot {
    // Item that appears in the title slot of the top bar.
    data object PRIMARY_TOP_BAR_SLOT : SingleSlot()

    // Item that appears only in the large screen layout in the secondary slot of the top bar.
    data object SECONDARY_TOP_BAR_SLOT : SingleSlot()

    // Item that appears in the main content area.
    // TODO: The main content area should use a route-based system to decide which plugin to use.
    data object MAIN_CONTENT : SingleSlot()

    // Item that appears in the bottom bar.
    data object BOTTOM_BAR : SingleSlot()
}

/**  */
sealed class MultiSlot : Slot {
    // Items that appears in the modal sidebar, drawer and nav rail.
    data object SIDEBAR_ITEMS : MultiSlot()

    // Items that appears in the action slot of the top bar.
    data object TOP_BAR_ACTION_ITEMS_SLOT : MultiSlot()

    // Item that appears in the overflow menu of the top bar.
    data object TOP_BAR_OVERFLOW_MENU_ITEMS_SLOT : MultiSlot()
}
