/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.filesapp.tests

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.shared.selection.SelectableItem
import com.android.filesapp.shared.selection.SelectionImpl
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SelectionTest {

    @Test
    fun selection_toggle_works() {
        val selection = SelectionImpl<SelectableItem>()
        val item1 = SelectableItem("item1")
        assertThat(selection.isSelected(item1)).isFalse()
        selection.toggle(item1)
        assertThat(selection.isSelected(item1)).isTrue()
        selection.toggle(item1)
        assertThat(selection.isSelected(item1)).isFalse()
    }

    @Test
    fun selection_clear_works() {
        val selection = SelectionImpl<SelectableItem>()
        val item1 = SelectableItem("item1")
        val item2 = SelectableItem("item2")
        selection.toggle(item1)
        selection.toggle(item2)
        assertThat(selection.selection.value).hasSize(2)
        selection.clear()
        assertThat(selection.selection.value).isEmpty()
    }
}
