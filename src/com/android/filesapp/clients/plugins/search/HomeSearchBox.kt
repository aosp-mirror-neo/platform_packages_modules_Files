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

package com.android.filesapp.clients.plugins.search

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.android.filesapp.R
import com.android.filesapp.clients.shared.input.MouseInputHandler
import com.android.filesapp.clients.shared.input.TouchInputHandler
import com.android.filesapp.clients.shared.input.pointerGestures
import com.android.filesapp.clients.shared.navigation.LocalNavigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.theme.sizes
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.clients.shared.ui.obtainViewModel

/**
 * Entry point for the search input box on the Home screen.
 *
 * This appears as a collapsed search bar but acts as a button to navigate to the dedicated Search
 * route. The alternatives in Material 3 are to use the [ExpandedDockedSearchBar] or the
 * [ExpandedFullScreenContainedSearchBar] where both of them take over the entire screen and don't
 * take into account the fact they are within a BottomSheet. To get around this, the SearchBar when
 * not expanded is visually the same, but we transition into an expanded SearchBar along with the
 * decoupled search results appears in the [SingleSlot.MainContent].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeSearchBox(viewModel: SearchViewModel = obtainViewModel()) {
    val navigator = LocalNavigator.current

    val navigateToSearch = { navigator.navigate(Route.Search) }

    SearchSurface(
        shape = SearchBarDefaults.inputFieldShape,
        modifier =
            Modifier.fillMaxWidth()
                .height(MaterialTheme.sizes.medium6)
                .pointerGestures(
                    touch = TouchInputHandler(onTap = navigateToSearch),
                    mouse = MouseInputHandler(onSingleClick = navigateToSearch),
                    role = Role.Button,
                ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = MaterialTheme.spacing.small1),
        ) {
            Icon(Icons.Default.Search, contentDescription = stringResource(R.string.search_icon))
            Text(
                text = stringResource(R.string.search_files_everywhere),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = MaterialTheme.spacing.small1),
            )
        }
    }
}
