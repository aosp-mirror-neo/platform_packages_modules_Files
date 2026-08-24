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

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.theme.iconSizes
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.clients.shared.user.UserProfile
import com.android.filesapp.clients.shared.user.UserProfile.ProfileType

private val MENU_WIDTH = 233.dp
private val MENU_ELEVATION = 3.dp
private const val DISABLED_ITEM_ALPHA = 0.38f

/**
 * A dropdown menu displaying available user profiles for switching.
 *
 * @param expanded Whether the dropdown menu is visible.
 * @param onDismissRequest Callback invoked when the user requests to dismiss the dropdown.
 * @param activeProfile The currently active [UserProfile].
 * @param allProfiles The list of all available [UserProfile] options.
 * @param onProfileSelected Callback invoked when a [UserProfile] is selected.
 * @param modifier The modifier to apply to the dropdown menu.
 * @param getBadge Optional provider to resolve custom badge bitmaps for a [UserProfile].
 */
@Composable
fun ProfileDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    activeProfile: UserProfile,
    allProfiles: List<UserProfile>,
    onProfileSelected: (UserProfile) -> Unit,
    modifier: Modifier = Modifier,
    getBadge: suspend (UserProfile) -> ImageBitmap? = { null },
) {
    val spacing = MaterialTheme.spacing
    val iconSizes = MaterialTheme.iconSizes

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.width(MENU_WIDTH),
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = MENU_ELEVATION,
    ) {
        allProfiles.forEach { profile ->
            val isActive = profile == activeProfile
            val label =
                profile.systemLabel
                    ?: if (profile.labelRes != 0) stringResource(profile.labelRes) else ""

            val itemModifier =
                Modifier.padding(horizontal = spacing.extraSmall2, vertical = spacing.extraSmall1)
                    .then(
                        if (isActive) {
                            Modifier.clip(MaterialTheme.shapes.medium)
                                .background(MaterialTheme.colorScheme.tertiaryContainer)
                        } else {
                            Modifier
                        }
                    )

            DropdownMenuItem(
                modifier = itemModifier,
                enabled = !isActive,
                text = { Text(text = label, style = MaterialTheme.typography.labelLarge) },
                onClick = {
                    onProfileSelected(profile)
                    onDismissRequest()
                },
                leadingIcon = {
                    ProfileIcon(
                        profile = profile,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(iconSizes.titleMedium),
                        contentDescription = label,
                        getBadge = getBadge,
                    )
                },
                trailingIcon = {
                    if (isActive) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(iconSizes.titleMedium),
                        )
                    }
                },
                colors =
                    MenuDefaults.itemColors(
                        textColor = MaterialTheme.colorScheme.onSurface,
                        leadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        trailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledTextColor =
                            if (isActive) MaterialTheme.colorScheme.onTertiaryContainer
                            else
                                MaterialTheme.colorScheme.onSurface.copy(
                                    alpha = DISABLED_ITEM_ALPHA
                                ),
                        disabledLeadingIconColor =
                            if (isActive) MaterialTheme.colorScheme.onSurfaceVariant
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                    alpha = DISABLED_ITEM_ALPHA
                                ),
                        disabledTrailingContentColor =
                            if (isActive) MaterialTheme.colorScheme.onTertiaryContainer
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                    alpha = DISABLED_ITEM_ALPHA
                                ),
                    ),
                contentPadding =
                    PaddingValues(horizontal = spacing.extraSmall6, vertical = spacing.extraSmall4),
            )
        }
    }
}

/**
 * Displays the appropriate icon or badge for a given [UserProfile].
 *
 * @param profile The user profile to display the icon for.
 * @param tint The tint color to apply to fallback vector icons.
 * @param modifier The modifier to apply to the icon.
 * @param contentDescription The content description for accessibility.
 * @param getBadge Optional provider to resolve custom badge bitmaps for a [UserProfile].
 */
@Composable
fun ProfileIcon(
    profile: UserProfile,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    getBadge: suspend (UserProfile) -> ImageBitmap? = { null },
) {
    val badgeBitmap by
        produceState<ImageBitmap?>(initialValue = null, profile, getBadge) {
            value = getBadge(profile)
        }

    badgeBitmap?.let { bitmap ->
        Image(bitmap = bitmap, contentDescription = contentDescription, modifier = modifier)
    }
        ?: Icon(
            imageVector = getIconForProfileType(profile.profileType),
            contentDescription = contentDescription,
            modifier = modifier,
            tint = tint,
        )
}

/**
 * Resolves a fallback [ImageVector] for a given [ProfileType].
 *
 * @param profileType The profile type to resolve an icon for.
 * @return The corresponding [ImageVector].
 */
fun getIconForProfileType(profileType: ProfileType): ImageVector {
    return when (profileType) {
        ProfileType.Personal -> Icons.Default.Person
        ProfileType.Work -> Icons.Default.Work
        ProfileType.PrivateSpace -> Icons.Default.Lock
        ProfileType.Unknown -> Icons.Default.Person
    }
}
