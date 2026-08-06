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

package com.android.filesapp.providers.local

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/**
 * Emits a conflated stream of storage state changes (mounts, unmounts, ejects, etc).
 *
 * Converts native Android `BroadcastReceiver` lifecycle events directly into a Kotlin `Flow`. The
 * underlying receiver is automatically unregistered when the collecting coroutine is cancelled.
 */
fun Context.observeStorageMountEvents(): Flow<Unit> =
    callbackFlow {
            val receiver =
                object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        trySend(Unit)
                    }
                }

            val filter =
                IntentFilter().apply {
                    addAction(Intent.ACTION_MEDIA_MOUNTED)
                    addAction(Intent.ACTION_MEDIA_UNMOUNTED)
                    addAction(Intent.ACTION_MEDIA_REMOVED)
                    addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
                    addAction(Intent.ACTION_MEDIA_EJECT)
                    addAction(Intent.ACTION_MEDIA_UNMOUNTABLE)
                    addAction(Intent.ACTION_MEDIA_SHARED)
                    addDataScheme("file")
                }

            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)

            // Emit immediately upon subscription so collectors receive the initial storage state.
            trySend(Unit)

            awaitClose {
                try {
                    unregisterReceiver(receiver)
                } catch (e: IllegalArgumentException) {
                    // Ignore: Receiver already unregistered or context destroyed
                }
            }
        }
        .conflate()
