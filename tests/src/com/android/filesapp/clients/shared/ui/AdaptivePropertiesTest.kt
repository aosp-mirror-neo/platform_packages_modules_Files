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

package com.android.filesapp.clients.shared.ui

import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@RunWith(AndroidJUnit4::class)
class AdaptivePropertiesTest {

    @Test
    fun adaptiveProperties_holdsCorrectWindowSizeClass() {
        val size = DpSize(1200.dp, 800.dp)
        val windowSizeClass = WindowSizeClass.calculateFromSize(size)
        val adaptiveProperties = AdaptiveProperties(windowSizeClass, isDesktop = true)

        assertThat(adaptiveProperties.windowSizeClass).isEqualTo(windowSizeClass)
    }

    @Test
    fun adaptiveProperties_holdsCorrectIsDesktop() {
        val size = DpSize(1200.dp, 800.dp)
        val windowSizeClass = WindowSizeClass.calculateFromSize(size)
        val adaptiveProperties = AdaptiveProperties(windowSizeClass, isDesktop = true)

        assertThat(adaptiveProperties.isDesktop).isTrue()
    }
}
