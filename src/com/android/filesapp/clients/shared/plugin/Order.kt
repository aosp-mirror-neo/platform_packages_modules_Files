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

/**
 * Plugins can register for Slots in the Compose tree. Slots can take 0..N Composables from
 * registered plugins. To ensure there is order across slots, each registration must be accompanied
 * by an Order.
 */
@JvmInline
value class Order(val value: Int) : Comparable<Order> {
    /** Helper functions to allow for easier operations like Order.FIRST + 1. */
    operator fun plus(increment: Int): Order = Order(this.value + increment)

    operator fun minus(decrement: Int): Order = Order(this.value - decrement)

    override fun compareTo(other: Order): Int = this.value.compareTo(other.value)

    companion object {
        val FIRST = Order(1)
        val SECOND = Order(2)
        val THIRD = Order(3)
    }
}
