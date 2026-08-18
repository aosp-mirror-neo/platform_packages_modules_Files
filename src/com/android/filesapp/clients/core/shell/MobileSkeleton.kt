/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.filesapp.clients.core.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.theme.radii
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties

@Composable
fun MobileSkeleton(
    rootsList: @Composable (onRootClicked: () -> Unit) -> Unit,
    topBar: @Composable (showNavIcon: Boolean, onNavIconClicked: () -> Unit) -> Unit,
    bottomBar: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val windowSizeClass = LocalAdaptiveProperties.current.windowSizeClass
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        when (windowSizeClass.widthSizeClass) {
            WindowWidthSizeClass.Compact -> {
                SkeletonScaffold(
                    topBar = { topBar(false) {} },
                    content = {
                        Box(
                            modifier =
                                Modifier.padding(horizontal = MaterialTheme.spacing.extraSmall6)
                        ) {
                            content()
                        }
                    },
                    floatingSelectionBar = { FloatingSelectionBar() },
                    modifier = Modifier.padding(bottom = MaterialTheme.spacing.extraSmall6),
                )
            }
            else -> {
                PermanentNavigationDrawer(
                    drawerContent = {
                        PermanentDrawerSheet(
                            modifier = Modifier.width(256.dp),
                            drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Box(
                                modifier =
                                    Modifier.padding(
                                        horizontal = MaterialTheme.spacing.extraSmall6,
                                        vertical = MaterialTheme.spacing.small1,
                                    )
                            ) {
                                rootsList {}
                            }
                        }
                    }
                ) {
                    SkeletonScaffold(
                        topBar = {
                            Box(
                                modifier =
                                    Modifier.padding(
                                        top = MaterialTheme.spacing.extraSmall2,
                                        bottom = MaterialTheme.spacing.extraSmall4,
                                    )
                            ) {
                                topBar(false) {}
                            }
                        },
                        content = {
                            Box(
                                modifier =
                                    Modifier.padding(bottom = MaterialTheme.spacing.extraSmall6)
                            ) {
                                content()
                            }
                        },
                        bottomBar = bottomBar,
                        floatingSelectionBar = { FloatingSelectionBar() },
                        modifier = Modifier.padding(end = MaterialTheme.spacing.extraSmall6),
                        topBarShape =
                            RoundedCornerShape(
                                topStart = MaterialTheme.radii.large1,
                                topEnd = MaterialTheme.radii.large1,
                                bottomStart = MaterialTheme.radii.extraSmall2,
                                bottomEnd = MaterialTheme.radii.extraSmall2,
                            ),
                        bottomBarShape =
                            RoundedCornerShape(
                                topStart = MaterialTheme.radii.extraSmall2,
                                topEnd = MaterialTheme.radii.extraSmall2,
                                bottomStart = MaterialTheme.radii.large1,
                                bottomEnd = MaterialTheme.radii.large1,
                            ),
                    )
                }
            }
        }
    }
}
