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
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.ConnectivityManager.NetworkCallback
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET
import android.net.NetworkRequest
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class NetworkMonitorTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    private val mockConnectivityManager = mock<ConnectivityManager>()
    private val mockNetworkCapabilities = mock<NetworkCapabilities>()
    private val mockActiveNetwork = mock<Network>()

    @Before
    fun setUp() {
        whenever(mockConnectivityManager.activeNetwork).thenReturn(mockActiveNetwork)
        whenever(mockConnectivityManager.getNetworkCapabilities(mockActiveNetwork))
            .thenReturn(mockNetworkCapabilities)
    }

    @Test
    fun initialStatus_isAvailable_whenConnected() =
        runTest(testDispatcher) {
            whenever(mockNetworkCapabilities.hasCapability(NET_CAPABILITY_INTERNET))
                .thenReturn(true)

            val wrappedContext =
                object : ContextWrapper(context) {
                    override fun getSystemService(name: String): Any? {
                        if (name == Context.CONNECTIVITY_SERVICE) return mockConnectivityManager
                        return super.getSystemService(name)
                    }
                }

            val networkMonitor = NetworkMonitor(wrappedContext, testScope)

            backgroundScope.launch { networkMonitor.networkStatus.collect {} }

            assertThat(networkMonitor.networkStatus.value).isEqualTo(NetworkStatus.Available)
        }

    @Test
    fun initialStatus_isUnavailable_whenNotConnected() =
        runTest(testDispatcher) {
            whenever(mockNetworkCapabilities.hasCapability(NET_CAPABILITY_INTERNET))
                .thenReturn(false)

            val wrappedContext =
                object : ContextWrapper(context) {
                    override fun getSystemService(name: String): Any? {
                        if (name == Context.CONNECTIVITY_SERVICE) return mockConnectivityManager
                        return super.getSystemService(name)
                    }
                }

            val networkMonitor = NetworkMonitor(wrappedContext, testScope)

            backgroundScope.launch { networkMonitor.networkStatus.collect {} }

            assertThat(networkMonitor.networkStatus.value).isEqualTo(NetworkStatus.Unavailable)
        }

    @Test
    fun registersCallback_onSubscription() =
        runTest(testDispatcher) {
            val wrappedContext =
                object : ContextWrapper(context) {
                    override fun getSystemService(name: String): Any? {
                        if (name == Context.CONNECTIVITY_SERVICE) return mockConnectivityManager
                        return super.getSystemService(name)
                    }
                }

            val networkMonitor = NetworkMonitor(wrappedContext, testScope)

            backgroundScope.launch { networkMonitor.networkStatus.collect {} }

            verify(mockConnectivityManager)
                .registerNetworkCallback(any<NetworkRequest>(), any<NetworkCallback>())
        }

    @Test
    fun statusUpdates_whenCallbackInvoked() =
        runTest(testDispatcher) {
            val wrappedContext =
                object : ContextWrapper(context) {
                    override fun getSystemService(name: String): Any? {
                        if (name == Context.CONNECTIVITY_SERVICE) return mockConnectivityManager
                        return super.getSystemService(name)
                    }
                }

            val networkMonitor = NetworkMonitor(wrappedContext, testScope)

            backgroundScope.launch { networkMonitor.networkStatus.collect {} }

            val callbackCaptor = argumentCaptor<NetworkCallback>()
            verify(mockConnectivityManager)
                .registerNetworkCallback(any<NetworkRequest>(), callbackCaptor.capture())
            val callback = callbackCaptor.firstValue

            // Initial state (Unavailable)
            whenever(mockNetworkCapabilities.hasCapability(NET_CAPABILITY_INTERNET))
                .thenReturn(false)
            assertThat(networkMonitor.networkStatus.value).isEqualTo(NetworkStatus.Unavailable)

            // Simulate Available
            callback.onAvailable(mockActiveNetwork)
            assertThat(networkMonitor.networkStatus.value).isEqualTo(NetworkStatus.Available)

            // Simulate Lost
            callback.onLost(mockActiveNetwork)
            assertThat(networkMonitor.networkStatus.value).isEqualTo(NetworkStatus.Unavailable)
        }

    @Test
    fun statusIsUnavailable_whenOnUnavailableCalled() =
        runTest(testDispatcher) {
            val wrappedContext =
                object : ContextWrapper(context) {
                    override fun getSystemService(name: String): Any? {
                        if (name == Context.CONNECTIVITY_SERVICE) return mockConnectivityManager
                        return super.getSystemService(name)
                    }
                }

            val networkMonitor = NetworkMonitor(wrappedContext, testScope)

            backgroundScope.launch { networkMonitor.networkStatus.collect {} }

            val callbackCaptor = argumentCaptor<NetworkCallback>()
            verify(mockConnectivityManager)
                .registerNetworkCallback(any<NetworkRequest>(), callbackCaptor.capture())
            val callback = callbackCaptor.firstValue

            // Simulate Available first
            callback.onAvailable(mockActiveNetwork)
            assertThat(networkMonitor.networkStatus.value).isEqualTo(NetworkStatus.Available)

            // Simulate Unavailable
            callback.onUnavailable()
            assertThat(networkMonitor.networkStatus.value).isEqualTo(NetworkStatus.Unavailable)
        }

    @Test
    fun statusIsUnavailable_whenConnectivityManagerMissing() =
        runTest(testDispatcher) {
            val wrappedContext =
                object : ContextWrapper(context) {
                    override fun getSystemService(name: String): Any? {
                        // Return null for ConnectivityManager
                        if (name == Context.CONNECTIVITY_SERVICE) return null
                        return super.getSystemService(name)
                    }
                }

            val networkMonitor = NetworkMonitor(wrappedContext, testScope)

            backgroundScope.launch { networkMonitor.networkStatus.collect {} }

            assertThat(networkMonitor.networkStatus.value).isEqualTo(NetworkStatus.Unavailable)
        }
}
