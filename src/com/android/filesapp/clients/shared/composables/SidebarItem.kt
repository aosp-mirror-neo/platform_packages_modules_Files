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

package com.android.filesapp.clients.shared.composables

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.theme.sizes

/**
 * Shared UI component for a sidebar item that handles navigation and selection state.
 *
 * Use this version when the label is a static string defined in resources. This is preferred for
 * most items as it ensures type safety for resource IDs.
 *
 * @param labelStringResId The string resource ID for the label to display.
 * @param icon The [ImageVector] icon to display.
 * @param route The [Route] to navigate to when clicked and to check against for selection state.
 */
@Composable
fun SidebarItem(@StringRes labelStringResId: Int, icon: ImageVector, route: Route) {
    SidebarItem(labelText = stringResource(labelStringResId), icon = icon, route = route)
}

/**
 * Shared UI component for a sidebar item that handles navigation and selection state.
 *
 * Use this version when the label text is dynamic (e.g., from a database, user input, or an
 * external provider) and cannot be represented by a static resource ID.
 *
 * @param labelText The raw string text to display as the label.
 * @param icon The composable to render as the item's icon.
 * @param route The [Route] to navigate to when clicked and to check against for selection state.
 * @param modifier The [Modifier] to apply to the item.
 */
@Composable
fun SidebarItem(
    labelText: String,
    icon: @Composable () -> Unit,
    route: Route,
    modifier: Modifier = Modifier,
) {
    val navigator = LocalNavigator.current
    val primaryRoute by navigator.primaryRoute.collectAsStateWithLifecycle()

    val isSelected = route.matchesSelectedRoute(primaryRoute)

    val labelTextStyle =
        if (isSelected) {
            MaterialTheme.typography.labelLargeEmphasized.copy(fontWeight = FontWeight.SemiBold)
        } else {
            MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium)
        }

    NavigationDrawerItem(
        label = { Text(labelText, style = labelTextStyle) },
        selected = isSelected,
        icon = icon,
        shape = CircleShape,
        onClick = { navigator.navigate(route) },
        modifier = modifier.height(MaterialTheme.sizes.medium4),
    )
}

/**
 * Shared UI component for a sidebar item that handles navigation and selection state.
 *
 * Use this version when the label text is dynamic (e.g., from a database, user input, or an
 * external provider) and cannot be represented by a static resource ID, and the icon is an
 * [ImageVector].
 *
 * @param labelText The raw string text to display as the label.
 * @param icon The [ImageVector] icon to display.
 * @param route The [Route] to navigate to when clicked and to check against for selection state.
 * @param modifier The [Modifier] to apply to the item.
 */
@Composable
fun SidebarItem(labelText: String, icon: ImageVector, route: Route, modifier: Modifier = Modifier) {
    SidebarItem(
        labelText = labelText,
        icon = { Icon(icon, contentDescription = null) },
        route = route,
        modifier = modifier,
    )
}
