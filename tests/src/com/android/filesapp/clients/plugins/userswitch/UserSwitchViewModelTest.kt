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

package com.android.filesapp.clients.plugins.userswitch

import android.content.Context
import android.os.Process
import android.os.UserHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.navigation.Route.DialogRoute.ProfileUnavailable
import com.android.filesapp.clients.shared.user.ProfileSwitchOutcome
import com.android.filesapp.clients.shared.user.UserMonitor
import com.android.filesapp.clients.shared.user.UserProfile
import com.android.filesapp.clients.shared.user.UserProfile.DisabledReason
import com.android.filesapp.clients.shared.user.UserProfileState
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class UserSwitchViewModelTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val userMonitor = mock<UserMonitor>()
    private val navigator = mock<Navigator>()

    private val myHandle = UserHandle.of(Process.myUserHandle().identifier)
    private val otherHandle = UserHandle.of(myHandle.identifier + 1)

    private val personalProfile = UserProfile(myHandle, R.string.profile_label_personal)
    private val workProfile = UserProfile(otherHandle, R.string.profile_label_work)

    private val userState =
        MutableStateFlow(
            UserProfileState(
                activeProfile = personalProfile,
                allProfiles = listOf(personalProfile, workProfile),
            )
        )
    private val primaryRoute = MutableStateFlow<Route?>(null)
    private val activeRoute = MutableStateFlow<Route?>(null)

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: UserSwitchViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        whenever(userMonitor.state).thenReturn(userState)
        whenever(navigator.primaryRoute).thenReturn(primaryRoute)
        whenever(navigator.activeRoute).thenReturn(activeRoute)
        viewModel = UserSwitchViewModel(userMonitor, navigator, context, testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun uiState_reflectsUserMonitorState() = runTest {
        val state = viewModel.switchUiState.value
        assertThat(state.activeProfile).isEqualTo(personalProfile)
        assertThat(state.allProfiles).containsExactly(personalProfile, workProfile)
    }

    @Test
    fun changeProfile_success_doesNotNavigate() {
        whenever(userMonitor.requestChangeProfile(workProfile))
            .thenReturn(ProfileSwitchOutcome.Success)

        viewModel.changeProfile(workProfile)

        verify(userMonitor).requestChangeProfile(workProfile)
        // Verify NO navigation happened
        verify(navigator, times(0)).navigate(any(), any())
    }

    @Test
    fun changeProfile_failure_navigatesToProfileUnavailable() {
        whenever(userMonitor.requestChangeProfile(workProfile))
            .thenReturn(ProfileSwitchOutcome.Failure(setOf(DisabledReason.QuietMode)))

        viewModel.changeProfile(workProfile)

        verify(navigator).navigate(eq(ProfileUnavailable(workProfile.handle.identifier)), any())
    }

    @Test
    fun errorDialogState_none_whenRouteIsNull() = runTest {
        backgroundScope.launch { viewModel.errorDialogState.collect {} }
        activeRoute.value = null
        runCurrent()
        assertThat(viewModel.errorDialogState.value).isNull()
    }

    @Test
    fun errorDialogState_resolvesQuietMode() = runTest {
        backgroundScope.launch { viewModel.errorDialogState.collect {} }

        val pausedWorkProfile = workProfile.copy(disabledReasons = setOf(DisabledReason.QuietMode))
        userState.value =
            UserProfileState(personalProfile, listOf(personalProfile, pausedWorkProfile))
        activeRoute.value = ProfileUnavailable(otherHandle.identifier)
        runCurrent()

        val dialogState = viewModel.errorDialogState.value
        assertThat(dialogState).isNotNull()
        assertThat(dialogState?.title).contains(context.getString(R.string.profile_label_work))
        assertThat(dialogState?.title).contains("paused")
    }

    @Test
    fun autoDismiss_whenProfileBecomesAvailable() = runTest {
        backgroundScope.launch { viewModel.errorDialogState.collect {} }

        val pausedWorkProfile = workProfile.copy(disabledReasons = setOf(DisabledReason.QuietMode))
        userState.value =
            UserProfileState(personalProfile, listOf(personalProfile, pausedWorkProfile))
        activeRoute.value = ProfileUnavailable(otherHandle.identifier)
        runCurrent()

        // Unpause the profile
        userState.value = UserProfileState(personalProfile, listOf(personalProfile, workProfile))
        runCurrent()

        // Verify auto-dismiss happened
        verify(navigator).navigateUp()
    }

    @Test
    fun errorDialogState_isStable_whenStateChangesButProfileStillDisabled() = runTest {
        backgroundScope.launch { viewModel.errorDialogState.collect {} }

        val pausedWorkProfile = workProfile.copy(disabledReasons = setOf(DisabledReason.QuietMode))
        userState.value =
            UserProfileState(personalProfile, listOf(personalProfile, pausedWorkProfile))
        activeRoute.value = ProfileUnavailable(otherHandle.identifier)
        runCurrent()

        val initialDialogState = viewModel.errorDialogState.value
        assertThat(initialDialogState).isNotNull()

        // Change the profile label in the state (simulated)
        val updatedPausedProfile = pausedWorkProfile.copy(systemLabel = "Updated Label")
        userState.value =
            UserProfileState(personalProfile, listOf(personalProfile, updatedPausedProfile))
        runCurrent()

        // Verify the dialog state is still the same (locked-in)
        assertThat(viewModel.errorDialogState.value).isEqualTo(initialDialogState)
    }

    @Test
    fun dismissDialog_callsNavigateUp() {
        viewModel.dismissDialog()
        verify(navigator).navigateUp()
    }

    @Test
    fun getUserBadge_returnsWithoutThrowing() = runTest {
        val badge = viewModel.getUserBadge(personalProfile)
        // Caches result and does not crash even if context has no badge
        val cachedBadge = viewModel.getUserBadge(personalProfile)
        assertThat(badge).isEqualTo(cachedBadge)
    }
}
