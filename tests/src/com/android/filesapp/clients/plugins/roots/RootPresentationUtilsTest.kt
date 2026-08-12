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

package com.android.filesapp.clients.plugins.roots

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.plugin.Order
import com.android.filesapp.shared.RootCategory
import com.android.filesapp.tests.helpers.createTestRoot
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RootPresentationUtilsTest {

    @Test
    fun toOrder_mapsCategoriesToExpectedPriorities() {
        assertThat(RootCategory.Recents.toOrder()).isEqualTo(Order(1))
        assertThat(RootCategory.HomeScreen.toOrder()).isEqualTo(Order(2))
        assertThat(RootCategory.Images.toOrder()).isEqualTo(Order(3))
        assertThat(RootCategory.Video.toOrder()).isEqualTo(Order(4))
        assertThat(RootCategory.Audio.toOrder()).isEqualTo(Order(5))
        assertThat(RootCategory.Documents.toOrder()).isEqualTo(Order(6))
        assertThat(RootCategory.Downloads.toOrder()).isEqualTo(Order(7))
        assertThat(RootCategory.Screenshots.toOrder()).isEqualTo(Order(8))
        assertThat(RootCategory.Local.toOrder()).isEqualTo(Order(9))
        assertThat(RootCategory.LinuxVm.toOrder()).isEqualTo(Order(10))
        assertThat(RootCategory.Mtp.toOrder()).isEqualTo(Order(11))
        assertThat(RootCategory.Sd.toOrder()).isEqualTo(Order(12))
        assertThat(RootCategory.Usb.toOrder()).isEqualTo(Order(13))
        assertThat(RootCategory.Trash.toOrder()).isEqualTo(Order(14))
        assertThat(RootCategory.Files.toOrder()).isEqualTo(Order(15))
        assertThat(RootCategory.Other.toOrder()).isEqualTo(Order(16))
        assertThat(RootCategory.Hidden.toOrder()).isEqualTo(Order(Int.MAX_VALUE))
    }

    @Test
    fun filterForSession_filtersHiddenRoots() {
        val visibleRoot =
            createTestRoot(id = "1", displayName = "Visible", category = RootCategory.Local)
        val hiddenRoot =
            createTestRoot(id = "2", displayName = "Hidden", category = RootCategory.Hidden)
        val roots = listOf(visibleRoot, hiddenRoot)

        val filtered = roots.filterForSession(RuntimeConfiguration())

        assertThat(filtered).containsExactly(visibleRoot)
    }

    @Test
    fun filterForSession_filtersNonLocalWhenLocalOnly() {
        val localRoot = createTestRoot(id = "1", displayName = "Local", isLocalOnly = true)
        val cloudRoot = createTestRoot(id = "2", displayName = "Cloud", isLocalOnly = false)
        val roots = listOf(localRoot, cloudRoot)

        val filtered = roots.filterForSession(RuntimeConfiguration(localOnly = true))

        assertThat(filtered).containsExactly(localRoot)
    }

    @Test
    fun filterForSession_keepsAllNonHiddenRootsWhenNotLocalOnly() {
        val localRoot = createTestRoot(id = "1", displayName = "Local", isLocalOnly = true)
        val cloudRoot = createTestRoot(id = "2", displayName = "Cloud", isLocalOnly = false)
        val roots = listOf(localRoot, cloudRoot)

        val filtered = roots.filterForSession(RuntimeConfiguration(localOnly = false))

        assertThat(filtered).containsExactly(localRoot, cloudRoot)
    }

    @Test
    fun orderRoots_ordersByDefaultOrder() {
        val other = createTestRoot(id = "1", displayName = "Z Other", category = RootCategory.Other)
        val sd = createTestRoot(id = "2", displayName = "Y SD", category = RootCategory.Sd)
        val local = createTestRoot(id = "3", displayName = "X Local", category = RootCategory.Local)
        val downloads =
            createTestRoot(id = "4", displayName = "W Downloads", category = RootCategory.Downloads)
        val images =
            createTestRoot(id = "5", displayName = "V Images", category = RootCategory.Images)
        val roots = listOf(other, sd, local, downloads, images)

        val ordered = roots.orderRoots()

        assertThat(ordered).containsExactly(images, downloads, local, sd, other).inOrder()
    }

    @Test
    fun orderRoots_ordersWithCustomOrderProvider() {
        val sd = createTestRoot(id = "1", displayName = "SD", category = RootCategory.Sd)
        val local = createTestRoot(id = "2", displayName = "Local", category = RootCategory.Local)
        val roots = listOf(local, sd)

        // Custom order putting SD before Local
        val customOrdered = roots.orderRoots { category ->
            when (category) {
                RootCategory.Sd -> Order.FIRST
                RootCategory.Local -> Order.SECOND
                else -> Order(100)
            }
        }

        assertThat(customOrdered).containsExactly(sd, local).inOrder()
    }

    @Test
    fun orderRoots_ordersAlphabeticallyWithinSameCategory() {
        val rootZ = createTestRoot(id = "1", displayName = "Zebra", category = RootCategory.Local)
        val rootA = createTestRoot(id = "2", displayName = "apple", category = RootCategory.Local)
        val rootM = createTestRoot(id = "3", displayName = "Mango", category = RootCategory.Local)
        val roots = listOf(rootZ, rootA, rootM)

        val ordered = roots.orderRoots()

        assertThat(ordered).containsExactly(rootA, rootM, rootZ).inOrder()
    }
}
