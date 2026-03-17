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

/**
 * An abstraction layer over [ContentResolver] for querying documents providers.
 *
 * This interface facilitates easier testing by providing a seam to inject fakes or mocks, avoiding
 * direct dependency on Android's [ContentResolver] in business logic.
 */
interface DocumentsProviderClient {
    /**
     * Queries the MediaProvider for recently accessed files.
     *
     * @return A [DocumentsProviderResults] object containing the recent files, null otherwise.
     */
    fun queryMediaProviderFileRecents(): DocumentsProviderResults?
}
