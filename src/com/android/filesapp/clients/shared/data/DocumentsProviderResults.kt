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

package com.android.filesapp.clients.shared.data

import com.android.filesapp.shared.Item

/**
 * Represents the results of a query to a documents provider.
 *
 * This interface abstracts the underlying [Cursor] and provides methods to retrieve [Item]s and
 * manage lifecycle-bound resources like observers for data changes.
 */
interface DocumentsProviderResults : AutoCloseable {
    /**
     * Maps the underlying data rows to a list of [Item]s.
     *
     * @return A list of items derived from the query results.
     */
    fun createItems(): List<Item>

    /** Suspends until the underlying data detects a change or the coroutine is cancelled. */
    suspend fun awaitChange()
}
