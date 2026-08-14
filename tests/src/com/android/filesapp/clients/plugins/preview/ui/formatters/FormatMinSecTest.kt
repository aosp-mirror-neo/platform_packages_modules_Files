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
package com.android.filesapp.clients.plugins.preview.ui.formatters

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Unit tests for the [formatMinSec] duration formatter. */
class FormatMinSecTest {

    @Test fun zero() = assertThat(formatMinSec(0)).isEqualTo("0:00")

    @Test fun padsSecondsBelowTen() = assertThat(formatMinSec(65_000)).isEqualTo("1:05")

    @Test fun exactMinute() = assertThat(formatMinSec(120_000)).isEqualTo("2:00")

    @Test fun dropsSubSecondMillis() = assertThat(formatMinSec(1_999)).isEqualTo("0:01")

    @Test fun negativeClampsToZero() = assertThat(formatMinSec(-1)).isEqualTo("0:00")

    @Test fun justUnderOneHour() = assertThat(formatMinSec(3_599_000)).isEqualTo("59:59")

    @Test fun exactlyOneHour() = assertThat(formatMinSec(3_600_000)).isEqualTo("1:00:00")

    @Test fun overOneHour() = assertThat(formatMinSec(4_500_000)).isEqualTo("1:15:00")

    @Test
    fun padsMinutesAndSecondsWhenHoursPresent() =
        assertThat(formatMinSec(7_509_000)).isEqualTo("2:05:09")
}
