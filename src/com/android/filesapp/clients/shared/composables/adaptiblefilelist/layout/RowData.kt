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

package com.android.filesapp.clients.shared.composables.adaptiblefilelist.layout

import com.android.filesapp.shared.ItemId

/**
 * RowData provides a stable base for holding the minimal representation of an [Item] for UI
 * composition. Each layout type should have its own specialization of this class that carries only
 * the specific properties useful to render a list row.
 */
abstract class RowData {
    abstract val itemId: ItemId
}
