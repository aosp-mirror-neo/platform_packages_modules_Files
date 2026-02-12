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

package com.android.filesapp.plugins.recents.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.filesapp.R
import com.android.filesapp.shared.navigation.LocalNavigator
import com.android.filesapp.shared.navigation.Route

/** UI component for the Recents entry in the sidebar. */
@Composable
fun RecentsSidebarItem() {
    val navigator = LocalNavigator.current
    val currentRoute by navigator.currentRoute.collectAsState()

    // Check if the current route matches the recents path.
    val isSelected = currentRoute == Route.RECENTS.path

    NavigationDrawerItem(
        label = { Text(stringResource(R.string.recents_root)) },
        selected = isSelected,
        icon = { Icon(Icons.Default.History, contentDescription = null) },
        shape = RoundedCornerShape(8.dp),
        onClick = { navigator.navigate(Route.RECENTS) },
    )
}
