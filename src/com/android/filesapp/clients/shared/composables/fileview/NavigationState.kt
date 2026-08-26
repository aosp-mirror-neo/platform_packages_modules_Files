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

import android.os.Parcelable
import androidx.compose.runtime.Immutable
import com.android.filesapp.shared.ItemId
import kotlinx.parcelize.Parcelize

/**
 * Tracks navigation and range selection state across items in a file view.
 *
 * @property lead The active [ItemId] cursor and endpoint of navigation or range selection.
 * @property anchor The origin reference [ItemId] where range selection began.
 * @property isAnchorDeselected Whether the current [anchor] was explicitly toggled off by the user
 *   and should be excluded from subsequent range selections.
 * @property showLeadFocusRing Whether a visual focus ring should be rendered on the current [lead]
 *   item.
 */
@Immutable
@Parcelize
data class NavigationState(
    val lead: ItemId? = null,
    val anchor: ItemId? = null,
    val isAnchorDeselected: Boolean = false,
    val showLeadFocusRing: Boolean = false,
) : Parcelable
