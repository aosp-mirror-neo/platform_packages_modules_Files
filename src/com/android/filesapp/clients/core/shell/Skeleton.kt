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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.android.filesapp.clients.shared.ui.LocalAdaptiveProperties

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
    floatingSelectionBar: @Composable BoxScope.() -> Unit = {},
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
            Box(modifier = Modifier.padding(padding).fillMaxSize()) {
                Column(modifier = Modifier.fillMaxHeight()) {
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
                floatingSelectionBar()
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
 * It may include a roots list which is either a permanent or modal drawer, depending on the screen
 * size and device type. The main content area (SkeletonScaffold) is a Scaffold with extra surfaces
 * and padding.
 *
 * @param rootsList The roots list. If displayed, it takes a callback `onRootClicked` which should
 *   be invoked when a root is selected to close the drawer.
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
    if (LocalAdaptiveProperties.current.isDesktop) {
        DesktopSkeleton(rootsList, topBar, bottomBar, content)
    } else {
        MobileSkeleton(rootsList, topBar, bottomBar, content)
    }
}
