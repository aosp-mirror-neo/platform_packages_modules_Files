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

package com.android.filesapp.clients.core.localservice

import android.os.UserHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.clients.shared.LocalServiceForActiveUser
import com.android.filesapp.clients.shared.localservice.LocalServiceConnector
import com.android.filesapp.clients.shared.user.UserMonitor
import com.android.filesapp.clients.shared.user.UserProfile
import com.android.filesapp.clients.shared.user.UserProfileState
import com.android.filesapp.shared.Root
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.LocalService
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class LocalServiceForActiveUserConnectorImplTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val localServiceConnector: LocalServiceConnector = mock()
    private val userMonitor: UserMonitor = mock()
    private val delegateService: LocalService = mock()

    private val userHandle1 = UserHandle.of(0)
    private val userHandle2 = UserHandle.of(10)

    private val userProfile1 = UserProfile(handle = userHandle1)
    private val userProfile2 = UserProfile(handle = userHandle2)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun service_emitsNull_whenLocalServiceIsNull() =
        runTest(testDispatcher) {
            val serviceFlow = MutableStateFlow<LocalService?>(null)
            val userStateFlow =
                MutableStateFlow(
                    UserProfileState(
                        activeProfile = userProfile1,
                        allProfiles = listOf(userProfile1),
                    )
                )

            whenever(localServiceConnector.service).thenReturn(serviceFlow)
            whenever(userMonitor.state).thenReturn(userStateFlow)

            val connector =
                LocalServiceForActiveUserConnectorImpl(
                    localServiceConnector = localServiceConnector,
                    userMonitor = userMonitor,
                    scope = backgroundScope,
                )

            backgroundScope.launch(testDispatcher) { connector.service.collect {} }
            testScheduler.advanceUntilIdle()

            assertThat(connector.service.value).isNull()
        }

    @Test
    fun service_emitsConfiguredInstance_andForwardsCalls() =
        runTest(testDispatcher) {
            val serviceFlow = MutableStateFlow<LocalService?>(delegateService)
            val userStateFlow =
                MutableStateFlow(
                    UserProfileState(
                        activeProfile = userProfile1,
                        allProfiles = listOf(userProfile1),
                    )
                )

            whenever(localServiceConnector.service).thenReturn(serviceFlow)
            whenever(userMonitor.state).thenReturn(userStateFlow)

            val expectedRootsFlow = flowOf(LoadingResponse.Success(emptyList<Root>()))
            whenever(delegateService.observeRoots(eq(userHandle1))).doReturn(expectedRootsFlow)

            val connector =
                LocalServiceForActiveUserConnectorImpl(
                    localServiceConnector = localServiceConnector,
                    userMonitor = userMonitor,
                    scope = backgroundScope,
                )

            backgroundScope.launch(testDispatcher) { connector.service.collect {} }
            testScheduler.advanceUntilIdle()

            val activeService = connector.service.value
            assertThat(activeService).isNotNull()

            val rootsResult = activeService!!.observeRoots()
            assertThat(rootsResult).isEqualTo(expectedRootsFlow)
            verify(delegateService).observeRoots(eq(userHandle1))
        }

    @Test
    fun service_reEmitsNewInstance_whenActiveUserChanges() =
        runTest(testDispatcher) {
            val serviceFlow = MutableStateFlow<LocalService?>(delegateService)
            val userStateFlow =
                MutableStateFlow(
                    UserProfileState(
                        activeProfile = userProfile1,
                        allProfiles = listOf(userProfile1, userProfile2),
                    )
                )

            whenever(localServiceConnector.service).thenReturn(serviceFlow)
            whenever(userMonitor.state).thenReturn(userStateFlow)

            val connector =
                LocalServiceForActiveUserConnectorImpl(
                    localServiceConnector = localServiceConnector,
                    userMonitor = userMonitor,
                    scope = backgroundScope,
                )

            backgroundScope.launch(testDispatcher) { connector.service.collect {} }
            testScheduler.advanceUntilIdle()

            val firstInstance = connector.service.value
            assertThat(firstInstance).isNotNull()

            userStateFlow.value =
                UserProfileState(
                    activeProfile = userProfile2,
                    allProfiles = listOf(userProfile1, userProfile2),
                )
            testScheduler.advanceUntilIdle()

            val secondInstance = connector.service.value
            assertThat(secondInstance).isNotNull()
            assertThat(secondInstance).isNotSameInstanceAs(firstInstance)
        }

    @Test
    fun service_doesNotEmitDuplicate_whenUnderlyingValuesUnchanged() =
        runTest(testDispatcher) {
            val serviceFlow = MutableStateFlow<LocalService?>(delegateService)
            val userStateFlow =
                MutableStateFlow(
                    UserProfileState(
                        activeProfile = userProfile1,
                        allProfiles = listOf(userProfile1),
                    )
                )

            whenever(localServiceConnector.service).thenReturn(serviceFlow)
            whenever(userMonitor.state).thenReturn(userStateFlow)

            val connector =
                LocalServiceForActiveUserConnectorImpl(
                    localServiceConnector = localServiceConnector,
                    userMonitor = userMonitor,
                    scope = backgroundScope,
                )

            val emittedList = mutableListOf<LocalServiceForActiveUser?>()
            backgroundScope.launch(testDispatcher) { connector.service.toList(emittedList) }
            testScheduler.advanceUntilIdle()

            // Trigger emission with the same activeProfile handle
            userStateFlow.value =
                UserProfileState(activeProfile = userProfile1, allProfiles = listOf(userProfile1))
            serviceFlow.value = delegateService
            testScheduler.advanceUntilIdle()

            assertThat(emittedList).containsExactly(null, connector.service.value).inOrder()
        }
}
