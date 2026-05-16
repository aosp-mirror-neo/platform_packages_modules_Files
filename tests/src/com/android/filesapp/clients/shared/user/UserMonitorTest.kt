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

package com.android.filesapp.clients.shared.user

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.CrossProfileApps
import android.content.pm.UserProperties
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.user.UserProfile.DisabledReason
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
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
class UserMonitorTest {

    private val context = mock<Context>()
    private val userManager = mock<UserManager>()
    private val crossProfileApps = mock<CrossProfileApps>()
    private val userContext = mock<Context>()
    private val userContextManager = mock<UserManager>()
    private val myHandle = UserHandle.of(Process.myUserHandle().identifier)
    private val otherHandle = UserHandle.of(myHandle.identifier + 1)
    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    @Before
    fun setUp() {
        whenever(context.getSystemService(UserManager::class.java)).thenReturn(userManager)
        whenever(context.getSystemService(CrossProfileApps::class.java))
            .thenReturn(crossProfileApps)
        whenever(crossProfileApps.targetUserProfiles).thenReturn(listOf(otherHandle))
        whenever(context.createContextAsUser(any(), any())).thenReturn(userContext)
        whenever(userContext.getSystemService(UserManager::class.java))
            .thenReturn(userContextManager)

        whenever(userManager.userProfiles).thenReturn(listOf(myHandle))
        whenever(userManager.isManagedProfile(any<Int>())).thenReturn(false)
        whenever(userManager.isQuietModeEnabled(any())).thenReturn(false)

        val userProperties = mock<UserProperties>()
        whenever(userManager.getUserProperties(any())).thenReturn(userProperties)
        whenever(userProperties.showInSharingSurfaces)
            .thenReturn(UserProperties.SHOW_IN_SHARING_SURFACES_SEPARATE)
        whenever(userProperties.showInQuietMode)
            .thenReturn(UserProperties.SHOW_IN_QUIET_MODE_DEFAULT)
        whenever(userProperties.crossProfileContentSharingStrategy)
            .thenReturn(UserProperties.CROSS_PROFILE_CONTENT_SHARING_NO_DELEGATION)
    }

    @Test
    fun initialState_reflectsCurrentUser() = runTest {
        val monitor = UserMonitor(context, testDispatcher, testScope)
        val job = monitor.state.launchIn(testScope)

        val state = monitor.state.value
        assertThat(state.activeProfile.handle).isEqualTo(myHandle)
        assertThat(state.activeProfile.labelRes).isEqualTo(R.string.profile_label_personal)

        job.cancel()
    }

    @Test
    fun requestChangeProfile_updatesState() = runTest {
        // Ensure the profile is recognized by the monitor from the start
        whenever(userManager.userProfiles).thenReturn(listOf(myHandle, otherHandle))
        whenever(userManager.isManagedProfile(otherHandle.identifier)).thenReturn(true)

        val monitor = UserMonitor(context, testDispatcher, testScope)
        val job = monitor.state.launchIn(testScope)

        val otherProfile = UserProfile(otherHandle, R.string.profile_label_work)
        val outcome = monitor.requestChangeProfile(otherProfile)

        assertThat(outcome).isEqualTo(ProfileSwitchOutcome.Success)

        val state = monitor.state.value
        assertThat(state.activeProfile.handle).isEqualTo(otherHandle)
        assertThat(state.activeProfile.labelRes).isEqualTo(R.string.profile_label_work)

        job.cancel()
    }

    @Test
    fun broadcast_refreshesProfiles() = runTest {
        val monitor = UserMonitor(context, testDispatcher, testScope)
        val receiverCaptor = argumentCaptor<BroadcastReceiver>()

        val job = monitor.state.launchIn(testScope)

        verify(context).registerReceiver(receiverCaptor.capture(), any(), any())

        whenever(userManager.userProfiles).thenReturn(listOf(myHandle, otherHandle))
        whenever(userManager.isManagedProfile(otherHandle.identifier)).thenReturn(true)

        receiverCaptor.firstValue.onReceive(context, Intent(Intent.ACTION_PROFILE_ADDED))

        val state = monitor.state.value
        assertThat(state.allProfiles).hasSize(2)
        assertThat(state.allProfiles.map { it.handle }).containsExactly(myHandle, otherHandle)
        assertThat(state.allProfiles.find { it.handle == otherHandle }?.labelRes)
            .isEqualTo(R.string.profile_label_work)

        job.cancel()
    }

    @Test
    fun refreshProfiles_activeProfileRemoved_fallsBackToCurrentUser() = runTest {
        whenever(userManager.userProfiles).thenReturn(listOf(myHandle, otherHandle))
        val monitor = UserMonitor(context, testDispatcher, testScope)
        val job = monitor.state.launchIn(testScope)

        val otherProfile = UserProfile(otherHandle, R.string.profile_label_work)
        monitor.requestChangeProfile(otherProfile)

        // Simulate profile removal
        whenever(userManager.userProfiles).thenReturn(listOf(myHandle))

        val receiverCaptor = argumentCaptor<BroadcastReceiver>()
        verify(context).registerReceiver(receiverCaptor.capture(), any(), any())
        receiverCaptor.firstValue.onReceive(context, Intent(Intent.ACTION_PROFILE_REMOVED))

        val state = monitor.state.value
        assertThat(state.activeProfile.handle).isEqualTo(myHandle)
        assertThat(state.allProfiles).hasSize(1)

        job.cancel()
    }

    @Test
    fun refreshProfiles_quietModeEnabled_fallsBackToCurrentUser() = runTest {
        whenever(userManager.userProfiles).thenReturn(listOf(myHandle, otherHandle))
        val monitor = UserMonitor(context, testDispatcher, testScope)
        val job = monitor.state.launchIn(testScope)

        val otherProfile = UserProfile(otherHandle, R.string.profile_label_work)
        monitor.requestChangeProfile(otherProfile)

        // Simulate quiet mode on Work Profile
        whenever(userManager.isQuietModeEnabled(otherHandle)).thenReturn(true)

        val receiverCaptor = argumentCaptor<BroadcastReceiver>()
        verify(context).registerReceiver(receiverCaptor.capture(), any(), any())
        receiverCaptor.firstValue.onReceive(context, Intent(Intent.ACTION_PROFILE_INACCESSIBLE))

        val state = monitor.state.value
        assertThat(state.activeProfile.handle).isEqualTo(myHandle)

        job.cancel()
    }

    @Test
    fun scopeCancellation_unregistersReceiver() = runTest {
        val monitor = UserMonitor(context, testDispatcher, testScope)
        val receiverCaptor = argumentCaptor<BroadcastReceiver>()

        val job = monitor.state.launchIn(testScope)
        verify(context).registerReceiver(receiverCaptor.capture(), any(), any())

        testScope.cancel()

        verify(context).unregisterReceiver(receiverCaptor.firstValue)
    }

    @Test
    fun requestChangeProfile_crossProfileBlocked_returnsError() = runTest {
        whenever(userManager.userProfiles).thenReturn(listOf(myHandle, otherHandle))
        // Block cross-profile by returning empty list
        whenever(crossProfileApps.targetUserProfiles).thenReturn(emptyList())

        val monitor = UserMonitor(context, testDispatcher, testScope)
        val job = monitor.state.launchIn(testScope)

        val otherProfile = UserProfile(otherHandle, R.string.profile_label_work)
        val outcome = monitor.requestChangeProfile(otherProfile)

        assertThat(outcome)
            .isEqualTo(ProfileSwitchOutcome.Failure(setOf(DisabledReason.CrossProfileNotAllowed)))

        val state = monitor.state.value
        // Should NOT switch profile
        assertThat(state.activeProfile.handle).isEqualTo(myHandle)

        job.cancel()
    }

    @Test
    fun requestChangeProfile_quietMode_returnsError() = runTest {
        whenever(userManager.userProfiles).thenReturn(listOf(myHandle, otherHandle))
        whenever(userManager.isQuietModeEnabled(otherHandle)).thenReturn(true)

        val monitor = UserMonitor(context, testDispatcher, testScope)
        val job = monitor.state.launchIn(testScope)

        val otherProfile = UserProfile(otherHandle)
        val outcome = monitor.requestChangeProfile(otherProfile)

        assertThat(outcome).isEqualTo(ProfileSwitchOutcome.Failure(setOf(DisabledReason.QuietMode)))

        val state = monitor.state.value
        // Should NOT switch profile
        assertThat(state.activeProfile.handle).isEqualTo(myHandle)

        job.cancel()
    }

    @Test
    fun refreshProfiles_quietModeHidden_filtersProfile() = runTest {
        whenever(userManager.userProfiles).thenReturn(listOf(myHandle, otherHandle))
        val monitor = UserMonitor(context, testDispatcher, testScope)
        val job = monitor.state.launchIn(testScope)

        // Initially should see both if not hidden
        assertThat(monitor.state.value.allProfiles).hasSize(2)

        // Simulate quiet mode AND SHOW_IN_QUIET_MODE_HIDDEN
        whenever(userManager.isQuietModeEnabled(otherHandle)).thenReturn(true)
        val quietHiddenProperties = mock<UserProperties>()
        whenever(quietHiddenProperties.showInSharingSurfaces)
            .thenReturn(UserProperties.SHOW_IN_SHARING_SURFACES_SEPARATE)
        whenever(quietHiddenProperties.showInQuietMode)
            .thenReturn(UserProperties.SHOW_IN_QUIET_MODE_HIDDEN)
        whenever(userManager.getUserProperties(otherHandle)).thenReturn(quietHiddenProperties)

        val receiverCaptor = argumentCaptor<BroadcastReceiver>()
        verify(context).registerReceiver(receiverCaptor.capture(), any(), any())
        receiverCaptor.firstValue.onReceive(context, Intent(Intent.ACTION_PROFILE_INACCESSIBLE))

        val state = monitor.state.value
        // otherHandle should now be filtered out
        assertThat(state.allProfiles).hasSize(1)
        assertThat(state.allProfiles.map { it.handle }).containsExactly(myHandle)

        job.cancel()
    }

    @Test
    fun requestChangeProfile_delegatesToParent() = runTest {
        val childHandle = UserHandle.of(myHandle.identifier + 2)
        whenever(userManager.userProfiles).thenReturn(listOf(myHandle, childHandle))
        whenever(userManager.isManagedProfile(childHandle.identifier)).thenReturn(true)

        // Configure child to delegate to parent
        val childProperties = mock<UserProperties>()
        whenever(childProperties.showInSharingSurfaces)
            .thenReturn(UserProperties.SHOW_IN_SHARING_SURFACES_SEPARATE)
        whenever(childProperties.crossProfileContentSharingStrategy)
            .thenReturn(UserProperties.CROSS_PROFILE_CONTENT_SHARING_DELEGATE_FROM_PARENT)
        whenever(userManager.getUserProperties(childHandle)).thenReturn(childProperties)

        // Parent is myHandle
        whenever(userManager.getProfileParent(childHandle)).thenReturn(myHandle)

        val monitor = UserMonitor(context, testDispatcher, testScope)
        val job = monitor.state.launchIn(testScope)

        val childProfile = UserProfile(childHandle, R.string.profile_label_work)
        val outcome = monitor.requestChangeProfile(childProfile)

        assertThat(outcome).isEqualTo(ProfileSwitchOutcome.Success)

        val state = monitor.state.value
        // Should ALLOW switch because parent is allowed (process owner)
        assertThat(state.activeProfile.handle).isEqualTo(childHandle)

        job.cancel()
    }

    @Test
    fun refreshProfiles_activeProfileQuietCheckThrows_fallsBackToCurrentUser() = runTest {
        whenever(userManager.userProfiles).thenReturn(listOf(myHandle, otherHandle))
        val monitor = UserMonitor(context, testDispatcher, testScope)
        val job = monitor.state.launchIn(testScope)

        val otherProfile = UserProfile(otherHandle, R.string.profile_label_work)
        monitor.requestChangeProfile(otherProfile)

        // Simulate profile removal / throw on quiet check
        whenever(userManager.isQuietModeEnabled(otherHandle)).thenThrow(IllegalArgumentException())

        val receiverCaptor = argumentCaptor<BroadcastReceiver>()
        verify(context).registerReceiver(receiverCaptor.capture(), any(), any())
        receiverCaptor.firstValue.onReceive(context, Intent(Intent.ACTION_PROFILE_INACCESSIBLE))

        val state = monitor.state.value
        // Should fallback because quiet check threw (treated as unavailable)
        assertThat(state.activeProfile.handle).isEqualTo(myHandle)

        job.cancel()
    }
}
