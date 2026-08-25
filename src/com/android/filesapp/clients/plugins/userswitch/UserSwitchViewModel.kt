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
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.filesapp.R
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route.DialogRoute.ProfileUnavailable
import com.android.filesapp.clients.shared.user.ProfileSwitchOutcome
import com.android.filesapp.clients.shared.user.UserMonitor
import com.android.filesapp.clients.shared.user.UserProfile
import com.android.filesapp.clients.shared.user.UserProfile.DisabledReason
import com.android.filesapp.clients.shared.user.UserProfileState
import com.android.filesapp.shared.Background
import com.android.filesapp.shared.extensions.requireSystemService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn

/** UI state for the user switch action button. */
data class UserSwitchUiState(val activeProfile: UserProfile, val allProfiles: List<UserProfile>)

/** UI state for the profile unavailable dialog. */
data class DialogUiState(val title: String, val message: String)

/**
 * UserSwitchViewModel coordinates profile switching and error handling for the user switch plugin.
 *
 * It observes the [UserMonitor] for profile changes and the [Navigator] for error route activation.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class UserSwitchViewModel
@Inject
constructor(
    private val userMonitor: UserMonitor,
    private val navigator: Navigator,
    @param:ApplicationContext private val context: Context,
    @param:Background private val backgroundDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val badgeCache = ConcurrentHashMap<UserHandle, Deferred<ImageBitmap?>>()

    /**
     * Resolves and returns the cached badge icon for the specified [UserProfile] on the background
     * dispatcher.
     *
     * @param profile The user profile to resolve the badge for.
     * @return The [ImageBitmap] badge if available, or null.
     */
    suspend fun getUserBadge(profile: UserProfile): ImageBitmap? =
        badgeCache
            .computeIfAbsent(profile.handle) { handle ->
                viewModelScope
                    .async(backgroundDispatcher) {
                        runCatching {
                                val userContext = context.createContextAsUser(handle, 0)
                                val userManager =
                                    userContext.requireSystemService<UserManager>().getOrThrow()
                                userManager.userBadge?.toBitmap()?.asImageBitmap()
                            }
                            .onFailure { e ->
                                if (e is CancellationException) throw e
                                Log.e(TAG, "Failed to get user badge for user $handle", e)
                            }
                            .getOrNull()
                    }
                    .apply {
                        // Evict failed or cancelled deferred results to allow subsequent retries.
                        invokeOnCompletion { err ->
                            if (err != null) {
                                badgeCache.remove(handle)
                            }
                        }
                    }
            }
            .await()

    /** The state of available profiles for the switcher UI. */
    val switchUiState: StateFlow<UserSwitchUiState> =
        userMonitor.state
            .map { UserSwitchUiState(it.activeProfile, it.allProfiles) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STATE_FLOW_STOP_TIMEOUT_MS),
                UserSwitchUiState(
                    userMonitor.state.value.activeProfile,
                    userMonitor.state.value.allProfiles,
                ),
            )

    /**
     * The resolved dialog content if the current route is [ProfileUnavailable].
     *
     * This flow "locks in" the initial UI state (title/message) when the route is first activated
     * to prevent text from changing underneath the user. It also automatically navigates up if the
     * profile becomes available, dismissing the dialog.
     */
    val errorDialogState: StateFlow<DialogUiState?> =
        navigator.activeRoute
            .flatMapLatest { route ->
                if (route is ProfileUnavailable) {
                    var capturedState: DialogUiState? = null
                    var hasNavigated = false

                    userMonitor.state
                        .onEach { state ->
                            val profile =
                                state.allProfiles.find { it.handle.identifier == route.userId }
                            val isUnavailable = profile != null && !profile.enabled
                            if (!isUnavailable && state.allProfiles.isNotEmpty() && !hasNavigated) {
                                hasNavigated = true
                                navigator.navigateUp()
                            }
                        }
                        .map { state ->
                            val profile =
                                state.allProfiles.find { it.handle.identifier == route.userId }
                            if (profile != null && !profile.enabled) {
                                // Lock in the first valid dialog state we can resolve
                                if (capturedState == null) {
                                    capturedState = resolveDialogState(route, state)
                                }
                                capturedState
                            } else {
                                null
                            }
                        }
                } else {
                    flowOf(null)
                }
            }
            .distinctUntilChanged()
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STATE_FLOW_STOP_TIMEOUT_MS),
                null,
            )

    /**
     * Attempts to change the active profile.
     *
     * If the switch fails, it navigates to the [ProfileUnavailable] route.
     */
    fun changeProfile(profile: UserProfile) {
        val outcome = userMonitor.requestChangeProfile(profile)
        if (outcome is ProfileSwitchOutcome.Failure) {
            navigator.navigate(ProfileUnavailable(profile.handle.identifier))
        }
    }

    /** Navigates back, dismissing any active dialog route. */
    fun dismissDialog() {
        navigator.navigateUp()
    }

    /**
     * Resolves the [DialogUiState] for a given [ProfileUnavailable] route based on the current
     * [UserProfileState].
     *
     * Note: This method only provides the initial state for the dialog. The profile's availability
     * can change while the dialog is active; the [errorDialogState] flow handles this by
     * automatically navigating up if the profile becomes enabled, effectively dismissing the
     * dialog.
     *
     * @param route The active navigation route, identifying the unavailable profile.
     * @param userState The current state of all user profiles.
     * @return The resolved dialog state with title and message, or null if it cannot be resolved.
     */
    private fun resolveDialogState(
        route: ProfileUnavailable,
        userState: UserProfileState,
    ): DialogUiState? {
        val profile =
            userState.allProfiles.find { it.handle.identifier == route.userId } ?: return null

        val profileLabel = profile.systemLabel ?: context.getString(profile.labelRes)
        val reasons = profile.disabledReasons

        return when {
            reasons.contains(DisabledReason.CrossProfileNotAllowed) ->
                DialogUiState(
                    title = context.getString(R.string.user_profile_access_blocked_dialog_title),
                    message = context.getString(R.string.user_profile_contact_admin_dialog_message),
                )
            reasons.contains(DisabledReason.QuietMode) ->
                DialogUiState(
                    title =
                        context.getString(
                            R.string.user_profile_unavailable_dialog_title,
                            profileLabel,
                        ),
                    message =
                        context.getString(
                            R.string.user_profile_unavailable_dialog_message,
                            profileLabel,
                        ),
                )
            else -> null
        }
    }

    companion object {
        private const val TAG = "UserSwitchViewModel"
        private const val STATE_FLOW_STOP_TIMEOUT_MS = 5000L
    }
}
