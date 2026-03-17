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
    // Item that appears in the title slot of the top bar.
    data object PRIMARY_TOP_BAR_SLOT : SingleSlot()

    // Item that appears only in the large screen layout in the secondary slot of the top bar.
    data object SECONDARY_TOP_BAR_SLOT : SingleSlot()

    // Item that appears in the main content area.
    data object MAIN_CONTENT : SingleSlot()

    // Item that appears in the bottom bar.
    data object BOTTOM_BAR : SingleSlot()

    // Items that appear in the homepage column area instead of [HOMEPAGE_NARROW_COLUMN_SLOT] when
    // fewer than the minimum 2 [HOMEPAGE_NARROW_COLUMN_SLOT]s are registered on large screen.
    // Plugins should register for both [HOMEPAGE_NARROW_COLUMN_SLOT] and
    // [HOMEPAGE_WIDE_COLUMN_SLOT], displaying the same content but with different widths.
    // TODO: Implement responsive slots to handle this better.
    data object HOMEPAGE_WIDE_COLUMN_SLOT : SingleSlot()
}

/**  */
sealed class MultiSlot : Slot {
    // Items that appears in the modal sidebar, drawer and nav rail.
    data object SIDEBAR_ITEMS : MultiSlot()

    // Items that appears in the action slot of the top bar.
    data object TOP_BAR_ACTION_ITEMS_SLOT : MultiSlot()

    // Item that appears in the overflow menu of the top bar.
    data object TOP_BAR_OVERFLOW_MENU_ITEMS_SLOT : MultiSlot()

    // Items that appear in the homepage horizontal area.
    data object HOMEPAGE_HORIZONTAL_SLOT : MultiSlot()

    // Items that appear at the bottom of home page in a 2 column configuration.
    // Plugins should register for both [HOMEPAGE_NARROW_COLUMN_SLOT] and
    // [HOMEPAGE_WIDE_COLUMN_SLOT], displaying the same content but with different widths.
    // TODO: Implement responsive slots to handle this better.
    data object HOMEPAGE_NARROW_COLUMN_SLOT : MultiSlot()
}
