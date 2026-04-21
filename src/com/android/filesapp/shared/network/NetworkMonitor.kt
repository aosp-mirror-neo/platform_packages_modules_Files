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

package com.android.filesapp.shared.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.ConnectivityManager.NetworkCallback
import android.net.Network
import android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET
import android.net.NetworkRequest
import android.util.Log
import com.android.filesapp.shared.extensions.requireSystemService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.channels.onFailure
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn

/**
 * Provides a long-living [SharedFlow] that represents the device's current network status given the
 * defined required capabilities.
 *
 * This is provided in the Application and will be lazily initialized to prevent it from being
 * created before it is needed, but will live as a singleton for the life of the application once
 * initialized.
 *
 * Will emit a value immediately of the current network status, and then re-emit on every network
 * condition change. Will replay the most recent value for new subscribers. Will stop emitting after
 * a brief delay when all subscribers have unsubscribed.
 *
 * **Note:** Accessing [ConnectivityManager.activeNetwork] and
 * [ConnectivityManager.getNetworkCapabilities] requires the
 * `android.permission.ACCESS_NETWORK_STATE` permission.
 *
 * Note: This implementation was copied from:
 * packages/providers/MediaProvider/photopicker/src/com/android/photopicker/core/network/NetworkMonitor.kt
 *
 * @property context This expects to receive the ApplicationContext for the current FilesApp
 *   session.
 * @property scope The [CoroutineScope] that the [NetworkStatus] flow will share in.
 */
class NetworkMonitor(context: Context, private val scope: CoroutineScope) {

    private val connectivityManagerResult: Result<ConnectivityManager> =
        context.requireSystemService()

    val networkStatus: StateFlow<NetworkStatus> =
        callbackFlow<NetworkStatus> {
                val connectivityManager =
                    connectivityManagerResult.getOrElse {
                        Log.e(TAG, "ConnectivityManager is null, cannot monitor network.")
                        trySend(NetworkStatus.Unavailable)
                        close()
                        return@callbackFlow
                    }

                val networkStatusCallback =
                    object : NetworkCallback() {
                        override fun onUnavailable() {
                            trySend(NetworkStatus.Unavailable).onFailure {
                                Log.e(TAG, "Failed to notify downstream onUnavailable.")
                            }
                        }

                        override fun onAvailable(network: Network) {
                            trySend(NetworkStatus.Available).onFailure {
                                Log.e(TAG, "Failed to notify downstream onAvailable.")
                            }
                        }

                        override fun onLost(network: Network) {
                            trySend(NetworkStatus.Unavailable).onFailure {
                                Log.e(TAG, "Failed to notify downstream onLost.")
                            }
                        }
                    }

                val request =
                    NetworkRequest.Builder().addCapability(NET_CAPABILITY_INTERNET).build()

                val isConnected =
                    connectivityManager
                        .getNetworkCapabilities(connectivityManager.activeNetwork)
                        ?.hasCapability(NET_CAPABILITY_INTERNET) ?: false

                trySend(if (isConnected) NetworkStatus.Available else NetworkStatus.Unavailable)

                connectivityManager.registerNetworkCallback(request, networkStatusCallback)

                awaitClose {
                    Log.d(TAG, "NetworkCallback was closed, unregistering.")
                    connectivityManager.unregisterNetworkCallback(networkStatusCallback)
                }
            }
            .distinctUntilChanged()
            .stateIn(
                scope,
                // Continue running this callback for up to [STOP_TIMEOUT_MILLIS] after the last
                // subscriber to allow any new filesapp sessions started before the deadline to
                // re-use this listener.
                SharingStarted.WhileSubscribed(stopTimeoutMillis = STOP_TIMEOUT_MILLIS),
                initialValue = NetworkStatus.Unknown,
            )

    companion object {
        const val TAG = "FilesAppNetworkMonitor"
        const val STOP_TIMEOUT_MILLIS: Long = 60000L // One minute
    }
}
