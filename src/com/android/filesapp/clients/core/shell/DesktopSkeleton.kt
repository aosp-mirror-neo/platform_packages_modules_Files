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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.configuration.LocalRuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.theme.radii
import com.android.filesapp.clients.shared.theme.spacing
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import kotlinx.coroutines.launch

@Composable
fun DesktopSkeleton(
    rootsList: @Composable (onRootClicked: () -> Unit) -> Unit,
    topBar: @Composable (showNavIcon: Boolean, onNavIconClicked: () -> Unit) -> Unit,
    bottomBar: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val windowSizeClass = LocalAdaptiveProperties.current.windowSizeClass
    val sessionType = LocalRuntimeConfiguration.current.type
    val isPicker =
        when (sessionType) {
            SessionType.OpenDocument,
            SessionType.CreateDocument,
            SessionType.GetContent,
            SessionType.OpenDocumentTree -> true
            SessionType.Manager,
            SessionType.Viewer -> false
        }

    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        when (windowSizeClass.widthSizeClass) {
            WindowWidthSizeClass.Compact -> {
                val drawerState = rememberDrawerState(DrawerValue.Closed)
                val scope = rememberCoroutineScope()
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier.width(256.dp),
                            drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Box(
                                modifier =
                                    Modifier.padding(
                                        start = MaterialTheme.spacing.extraSmall6,
                                        end = MaterialTheme.spacing.extraSmall6,
                                        top = MaterialTheme.spacing.small3,
                                        bottom = MaterialTheme.spacing.small1,
                                    )
                            ) {
                                rootsList { scope.launch { drawerState.close() } }
                            }
                        }
                    },
                ) {
                    SkeletonScaffold(
                        topBar = { topBar(true) { scope.launch { drawerState.open() } } },
                        content = {
                            Box(
                                modifier =
                                    Modifier.padding(horizontal = MaterialTheme.spacing.extraSmall6)
                            ) {
                                content()
                            }
                        },
                        bottomBar = {
                            Box(
                                modifier =
                                    Modifier.padding(horizontal = MaterialTheme.spacing.extraSmall6)
                            ) {
                                AdaptiveBottomBar(isPicker = isPicker, bottomBar = bottomBar)
                            }
                        },
                        modifier = Modifier.padding(bottom = MaterialTheme.spacing.extraSmall6),
                    )
                }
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
                        bottomBar = {
                            AdaptiveBottomBar(isPicker = isPicker, bottomBar = bottomBar)
                        },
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

@Composable
private fun AdaptiveBottomBar(
    isPicker: Boolean,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isPicker) {
        Column(modifier = modifier) {
            bottomBar()
            DesktopPickerFooter()
        }
    } else {
        Surface(modifier = modifier) { bottomBar() }
    }
}
