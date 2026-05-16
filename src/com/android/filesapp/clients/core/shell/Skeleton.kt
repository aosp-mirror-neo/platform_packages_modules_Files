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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties
import kotlinx.coroutines.launch

private enum class NavDrawerType {
    Permanent,
    Modal,
}

private fun navDrawerType(widthSizeClass: WindowWidthSizeClass): NavDrawerType {
    return if (widthSizeClass == WindowWidthSizeClass.Compact) {
        NavDrawerType.Modal
    } else {
        NavDrawerType.Permanent
    }
}

/** A scaffold with extra padding, surfaces, and rounded corners (card/list-ish look). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkeletonScaffold(
    topBar: @Composable () -> Unit,
    content: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    topBarShape: Shape = RectangleShape,
    bottomBarShape: Shape = RectangleShape,
) {
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        topBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = topBarShape,
                color = MaterialTheme.colorScheme.surfaceBright,
            ) {
                topBar()
            }
        },
        content = { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxHeight()) {
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.surfaceBright,
                ) {
                    content()
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceBright,
                modifier = Modifier.fillMaxWidth(),
                shape = bottomBarShape,
            ) {
                bottomBar()
            }
        },
    )
}

/**
 * Main skeleton of the app.
 *
 * It includes a roots list which is either a permanent or modal drawer, depending on the screen
 * size. The main content area (SkeletonScaffold) is a Scaffold with extra surfaces and padding.
 *
 * @param rootsList The roots list. It takes a callback `onRootClicked` which should be invoked when
 *   a root is selected to close the drawer.
 * @param topBar The app bar includes the navigation icon which should call the provided callback to
 *   open the drawer.
 * @param content The main content of the screen, usually a file list/grid.
 * @param bottomBar Usually should be the breadcrumb.
 */
@Composable
fun Skeleton(
    rootsList: @Composable (onRootClicked: () -> Unit) -> Unit,
    topBar: @Composable (showNavIcon: Boolean, onNavIconClicked: () -> Unit) -> Unit,
    bottomBar: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val windowSizeClass = LocalAdaptiveProperties.current.windowSizeClass
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        when (navDrawerType(windowSizeClass.widthSizeClass)) {
            NavDrawerType.Permanent -> {
                PermanentNavigationDrawer(
                    drawerContent = {
                        PermanentDrawerSheet(
                            modifier = Modifier.width(256.dp),
                            drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            rootsList {}
                        }
                    }
                ) {
                    SkeletonScaffold(
                        topBar = { topBar(false) {} },
                        content = content,
                        bottomBar = bottomBar,
                        modifier = Modifier.padding(top = 16.dp, bottom = 16.dp, end = 16.dp),
                        topBarShape =
                            RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = 16.dp,
                                bottomStart = 4.dp,
                                bottomEnd = 4.dp,
                            ),
                        bottomBarShape =
                            RoundedCornerShape(
                                topStart = 4.dp,
                                topEnd = 4.dp,
                                bottomStart = 16.dp,
                                bottomEnd = 16.dp,
                            ),
                    )
                }
            }
            NavDrawerType.Modal -> {
                val drawerState = rememberDrawerState(DrawerValue.Closed)
                val scope = rememberCoroutineScope()
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier.width(256.dp),
                            drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            rootsList { scope.launch { drawerState.close() } }
                        }
                    },
                ) {
                    SkeletonScaffold(
                        topBar = { topBar(true) { scope.launch { drawerState.open() } } },
                        content = content,
                        bottomBar = bottomBar,
                    )
                }
            }
        }
    }
}
