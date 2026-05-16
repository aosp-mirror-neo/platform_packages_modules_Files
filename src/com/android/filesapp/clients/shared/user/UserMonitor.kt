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

package com.android.filesapp.clients.shared.user

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.CrossProfileApps
import android.content.pm.UserProperties
import android.content.res.Resources
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import androidx.compose.runtime.staticCompositionLocalOf
import com.android.filesapp.R
import com.android.filesapp.clients.shared.user.UserProfile.DisabledReason
import com.android.filesapp.shared.extensions.requireSystemService
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/**
 * Monitors and manages user profiles within the application.
 *
 * This component is responsible for identifying the active user profile and maintaining a list of
 * all available profiles. It listens for system broadcasts related to profile changes and updates
 * its state accordingly.
 */
class UserMonitor(
    private val context: Context,
    private val dispatcher: CoroutineDispatcher,
    private val scope: CoroutineScope,
) {
    private val userManager = context.requireSystemService<UserManager>().getOrThrow()
    private val crossProfileApps = context.requireSystemService<CrossProfileApps>().getOrThrow()
    private val processOwnerUserHandle = Process.myUserHandle()

    private val manualProfileSelection = MutableStateFlow<UserProfile?>(null)

    /** The current state of user profiles, driven by system changes and manual selection. */
    val state: StateFlow<UserProfileState> =
        combine(observeAvailableProfiles(), manualProfileSelection) { allProfiles, manualProfile ->
                UserProfileState(
                    activeProfile = resolveActiveProfile(allProfiles, manualProfile),
                    allProfiles = allProfiles,
                )
            }
            .flowOn(dispatcher)
            .stateIn(
                scope = scope,
                started = SharingStarted.WhileSubscribed(STATE_FLOW_STOP_TIMEOUT_MS),
                initialValue =
                    UserProfileState(
                        activeProfile = UserProfile(processOwnerUserHandle),
                        allProfiles = emptyList(),
                    ),
            )

    /**
     * Changes the active user profile.
     *
     * @param profile The new [UserProfile] to set as active.
     * @return The [ProfileSwitchOutcome] of the change operation.
     */
    fun requestChangeProfile(profile: UserProfile): ProfileSwitchOutcome {
        val currentProfile =
            state.value.allProfiles.find { it.handle == profile.handle }
                ?: return ProfileSwitchOutcome.Failure(setOf(DisabledReason.UnknownProfile))

        return if (currentProfile.enabled) {
            manualProfileSelection.value = currentProfile
            ProfileSwitchOutcome.Success
        } else {
            ProfileSwitchOutcome.Failure(currentProfile.disabledReasons)
        }
    }

    /** Respects Android V properties to prevent leaking hidden profiles like Private Space. */
    private fun UserHandle.shouldShowProfile(): Boolean {
        val (properties, isQuietMode) =
            try {
                val props = userManager.getUserProperties(this)
                val quiet = userManager.isQuietModeEnabled(this)
                props to quiet
            } catch (e: IllegalArgumentException) {
                Log.e(TAG, "Profile removed while checking visibility: $this", e)
                return false
            }

        val showInSharing =
            properties.showInSharingSurfaces == UserProperties.SHOW_IN_SHARING_SURFACES_SEPARATE
        val hideInQuietMode = properties.showInQuietMode == UserProperties.SHOW_IN_QUIET_MODE_HIDDEN

        return !(isQuietMode && hideInQuietMode) && showInSharing
    }

    /**
     * Verifies that cross-profile app delegation or intent forwarders are active for the target
     * handle to prevent fatal SecurityExceptions during context switching or file access.
     */
    private fun isCrossProfileAllowed(handle: UserHandle): Boolean {
        if (handle == processOwnerUserHandle) return true

        val evaluationHandle =
            try {
                val properties = userManager.getUserProperties(handle)
                if (
                    properties.crossProfileContentSharingStrategy ==
                        UserProperties.CROSS_PROFILE_CONTENT_SHARING_DELEGATE_FROM_PARENT
                ) {
                    userManager.getProfileParent(handle) ?: handle
                } else {
                    handle
                }
            } catch (e: IllegalArgumentException) {
                Log.e(TAG, "Profile invalid or removed during cross-profile check: $handle", e)
                return false
            }

        if (evaluationHandle == processOwnerUserHandle) return true
        return crossProfileApps.targetUserProfiles.contains(evaluationHandle)
    }

    /**
     * Uses UserContext to fetch profile labels, as enterprise IT admins can dynamically overwrite
     * them (e.g., "Acme Corp Work Profile") via MDM policies, making this the only robust way to
     * resolve identity.
     */
    private fun UserHandle.toUserProfile(): UserProfile {
        val systemLabel =
            runCatching {
                    val userContext = context.createContextAsUser(this, 0)
                    val userContextManager =
                        userContext.requireSystemService<UserManager>().getOrThrow()
                    userContextManager.profileLabel?.toString()
                }
                .onFailure { e ->
                    val message =
                        when (e) {
                            is SecurityException -> "Failed to create context or fetch resources"
                            is Resources.NotFoundException -> "Failed to resolve resources"
                            is IllegalStateException -> "Failed to fetch resources"
                            else -> "Unknown exception fetching resources"
                        }
                    Log.e(TAG, "$message for user $this", e)
                }
                .getOrNull()

        val isQuietMode =
            try {
                userManager.isQuietModeEnabled(this)
            } catch (e: IllegalArgumentException) {
                Log.e(TAG, "Profile removed while checking quiet mode in toUserProfile: $this", e)
                true // Treat as quiet/unavailable if removed
            }

        val labelRes =
            if (systemLabel == null) {
                if (userManager.isManagedProfile(this.identifier)) {
                    R.string.profile_label_work
                } else {
                    R.string.profile_label_personal
                }
            } else {
                0
            }

        val disabledReasons = buildSet {
            if (isQuietMode) add(DisabledReason.QuietMode)
            if (!isCrossProfileAllowed(this@toUserProfile)) {
                add(DisabledReason.CrossProfileNotAllowed)
            }
        }
        return UserProfile(this, labelRes, systemLabel, isQuietMode, disabledReasons)
    }

    private fun observeAvailableProfiles(): Flow<List<UserProfile>> =
        callbackFlow {
                val receiver =
                    object : BroadcastReceiver() {
                        override fun onReceive(context: Context, intent: Intent) {
                            // Trigger refresh for profile accessibility changes, additions, or
                            // removals.
                            trySend(Unit)
                        }
                    }

                val filter =
                    IntentFilter().apply {
                        addAction(Intent.ACTION_PROFILE_ADDED)
                        addAction(Intent.ACTION_PROFILE_REMOVED)
                        addAction(Intent.ACTION_PROFILE_ACCESSIBLE)
                        addAction(Intent.ACTION_PROFILE_INACCESSIBLE)
                    }

                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
                awaitClose { context.unregisterReceiver(receiver) }
            }
            .buffer(Channel.CONFLATED)
            .onStart { emit(Unit) }
            .map {
                // Filter profiles to respect Android V Private Space isolation requirements.
                userManager.userProfiles
                    .filter { it.shouldShowProfile() }
                    .map { it.toUserProfile() }
            }
            .flowOn(dispatcher)

    private fun resolveActiveProfile(
        allProfiles: List<UserProfile>,
        manualProfile: UserProfile?,
    ): UserProfile {
        val activeProfile = allProfiles.find { it.handle == manualProfile?.handle && it.enabled }

        if (activeProfile != null) {
            return activeProfile
        }

        return allProfiles.find { it.handle == processOwnerUserHandle }
            ?: allProfiles.firstOrNull()
            ?: processOwnerUserHandle.toUserProfile()
    }

    companion object {
        private const val TAG = "UserMonitor"
        private const val STATE_FLOW_STOP_TIMEOUT_MS = 5000L
    }
}

/** Global provider for accessing the [UserMonitor] within the Compose tree. */
val LocalUserMonitor = staticCompositionLocalOf<UserMonitor> { error("No UserMonitor provided") }
