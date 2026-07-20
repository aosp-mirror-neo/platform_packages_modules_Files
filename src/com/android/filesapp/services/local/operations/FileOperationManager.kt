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

package com.android.filesapp.services.local.operations

import android.util.Log
import com.android.filesapp.shared.capability.Deletable
import com.android.filesapp.shared.localservice.OperationId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A central manager for handling long-running background operations like copy, move, and delete.
 *
 * This manager will talk through the [android.os.storage.FileManager] APIs to perform the
 * operations and maintain the progress callbacks to running jobs across multiple instances.
 *
 * All methods for these operations should be asynchronous, they should fire off an operation and
 * not block the caller whilst the operation is completing.
 */
@Singleton
class FileOperationManager @Inject constructor() {

    /**
     * Enqueues a batch of items to be deleted in the background.
     *
     * @param deletables The list of [Deletable] items.
     * @return A [Result] containing the generated [OperationId].
     */
    fun enqueueDelete(deletables: List<Deletable>): Result<OperationId> {
        // TODO(b/505175596): implement the FileManager APIs when they are available
        Log.i(TAG, "Enqueued deletion for ${deletables.size} items")
        val operationId = OperationId(UUID.randomUUID().toString())
        return Result.success(operationId)
    }

    companion object {
        private const val TAG = "FileOperationManager"
    }
}
