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

import com.android.filesapp.clients.shared.composables.adaptiblefilelist.interaction.RowIntent
import com.android.filesapp.shared.Item

/**
 * Layout provides the base for defining how items are transformed into renderable data. Concrete
 * implementations should specify the property mapping and translate user actions into high level
 * [RowIntent] signals.
 */
abstract class Layout {
    abstract val onIntent: (Item, RowIntent) -> Unit

    abstract fun buildRowData(item: Item): RowData
}
