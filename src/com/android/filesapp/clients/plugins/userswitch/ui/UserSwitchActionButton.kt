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

package com.android.filesapp.clients.plugins.userswitch.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.R
import com.android.filesapp.clients.plugins.userswitch.UserSwitchViewModel
import com.android.filesapp.clients.shared.input.MouseInputHandler
import com.android.filesapp.clients.shared.input.TouchInputHandler
import com.android.filesapp.clients.shared.input.pointerGestures
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.clients.shared.ui.obtainViewModel
import com.android.filesapp.clients.shared.user.UserProfile

/**
 * A stateful button that allows users to switch between different profiles.
 *
 * This version obtains the [UserSwitchViewModel] and observes its state.
 */
@Composable
fun UserSwitchActionButton(viewModel: UserSwitchViewModel = obtainViewModel()) {
    val state by viewModel.switchUiState.collectAsStateWithLifecycle()

    UserSwitchActionButton(
        activeProfile = state.activeProfile,
        allProfiles = state.allProfiles,
        onProfileSelected = viewModel::changeProfile,
        getBadge = viewModel::getUserBadge,
    )
}

/**
 * A stateless button that allows users to switch between different profiles.
 *
 * This version receives its state as parameters, making it easier to test and reuse in different
 * contexts.
 *
 * @param activeProfile The currently active profile.
 * @param allProfiles The list of all available profiles.
 * @param onProfileSelected Callback invoked when a profile is selected.
 * @param modifier The modifier to apply to this composable.
 * @param getBadge Optional provider to resolve custom badge bitmaps for a [UserProfile].
 */
@Composable
fun UserSwitchActionButton(
    activeProfile: UserProfile,
    allProfiles: List<UserProfile>,
    onProfileSelected: (UserProfile) -> Unit,
    modifier: Modifier = Modifier,
    getBadge: suspend (UserProfile) -> ImageBitmap? = { null },
) {
    if (allProfiles.size > 1) {
        var expanded by remember { mutableStateOf(false) }

        Box(modifier = modifier) {
            ProfileSwitcher(
                activeProfile = activeProfile,
                isExpanded = expanded,
                onClick = { expanded = true },
                contentDescriptionRes = R.string.user_profile_switcher_content_description,
                getBadge = getBadge,
            )
            ProfileDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                activeProfile = activeProfile,
                allProfiles = allProfiles,
                onProfileSelected = { profile ->
                    // TODO(b/505227882): Switch the route to the root directory on user
                    // change.
                    onProfileSelected(profile)
                },
                getBadge = getBadge,
            )
        }
    }
}

/**
 * A pill-shaped profile switcher component.
 *
 * @param activeProfile The currently active profile.
 * @param isExpanded Whether the switcher is currently expanded (dropdown open).
 * @param onClick Callback invoked when the switcher is clicked.
 * @param contentDescriptionRes The resource ID for the accessibility description.
 * @param modifier The modifier to apply to this composable.
 * @param getBadge Optional provider to resolve custom badge bitmaps for a [UserProfile].
 */
@Composable
private fun ProfileSwitcher(
    activeProfile: UserProfile,
    isExpanded: Boolean,
    onClick: () -> Unit,
    @StringRes contentDescriptionRes: Int,
    modifier: Modifier = Modifier,
    getBadge: suspend (UserProfile) -> ImageBitmap? = { null },
) {
    val spacing = MaterialTheme.spacing
    val rotation by
        animateFloatAsState(targetValue = if (isExpanded) 180f else 0f, label = "rotation")
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier =
            modifier
                .minimumInteractiveComponentSize()
                .size(width = 66.dp, height = 40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .indication(interactionSource, ripple())
                .pointerGestures(
                    touch = TouchInputHandler(onTap = onClick),
                    mouse = MouseInputHandler(onSingleClick = onClick),
                    interactionSource = interactionSource,
                    role = Role.Button,
                )
                .padding(
                    start = spacing.small1,
                    top = spacing.extraSmall5,
                    end = spacing.extraSmall4,
                    bottom = spacing.extraSmall5,
                ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.none),
    ) {
        ProfileIcon(
            profile = activeProfile,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
            contentDescription = stringResource(contentDescriptionRes),
            getBadge = getBadge,
        )
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            modifier = Modifier.size(18.dp).rotate(rotation),
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}
