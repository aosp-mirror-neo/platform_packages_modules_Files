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

package com.android.filesapp.clients.shared.composables.adaptiblefilelist.compact

import com.android.filesapp.clients.shared.composables.adaptiblefilelist.interaction.RowIntent
import com.android.filesapp.clients.shared.composables.adaptiblefilelist.layout.RowData
import com.android.filesapp.shared.ItemId

/**
 * CompactRowData provides a minimal representation of a file or directory for the compact list
 * view. While the backend Item contains the full source of truth and may grow with more properties,
 * this class only carries the specific values needed for display. This keeps the rendering data
 * lightweight and ensures efficient UI composition.
 */
data class CompactRowData(
    override val itemId: ItemId,
    val displayName: String,
    val sizeBytes: Long,
    val dateModified: Long,
    val mimeType: String?,
    val onIntent: (RowIntent) -> Unit,
) : RowData()
