/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.filesapp.clients

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.android.filesapp.clients.core.PluginManager
import com.android.filesapp.clients.core.SelectionNavigationCoordinator
import com.android.filesapp.clients.core.configuration.ResultEvent
import com.android.filesapp.clients.core.configuration.SessionResultDeferred
import com.android.filesapp.clients.core.configuration.getPhotopickerGetContentComponentNameForType
import com.android.filesapp.clients.core.configuration.shouldForwardIntentToPhotopicker
import com.android.filesapp.clients.core.configuration.toRuntimeConfiguration
import com.android.filesapp.clients.core.shell.FilesScreen
import com.android.filesapp.clients.core.shell.FilesTheme
import com.android.filesapp.clients.core.shell.ManagerLayout
import com.android.filesapp.clients.core.shell.PickerLayout
import com.android.filesapp.clients.shared.configuration.LocalRuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.localservice.LocalServiceConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.plugin.LocalSlotRenderer
import com.android.filesapp.clients.shared.selection.LocalSelection
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.user.LocalUserMonitor
import com.android.filesapp.clients.shared.user.UserMonitor
import com.android.filesapp.shared.Item
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * The main entry point for the Files application.
 *
 * This Activity serves as the host for the Compose UI content. Its primary responsibility is to
 * initialize the dependency injection graph via Hilt and bootstrap the application shell.
 *
 * Note: This class must remain `open` to allow [PickActivity] to inherit from it. PickActivity
 * relies on subclassing MainActivity to reuse its window configuration and DI setup while properly
 * rendering its own customized `Theme.FilesApp.Picker` theme (which `activity-alias` cannot apply
 * predictably).
 */
@AndroidEntryPoint(ComponentActivity::class)
open class MainActivity : Hilt_MainActivity() {

    /** The central manager for all UI plugins. */
    @Inject lateinit var pluginManager: PluginManager

    /** Monitors user profile changes. */
    @Inject lateinit var userMonitor: UserMonitor

    /** For managing the lifetime of the local bound service. */
    @Inject lateinit var localServiceConnector: LocalServiceConnector

    /** Shared selection state provider. */
    @Inject lateinit var selection: Selection<Item>

    /** Shared navigator. */
    @Inject lateinit var navigator: Navigator

    /** Global session coordinator. */
    @Inject lateinit var session: Session

    /** Bridge for signaling session completion. */
    @Inject lateinit var sessionResult: SessionResultDeferred

    /** Coordinates clearing of selection when navigation routes change. */
    @Inject lateinit var selectionNavigationCoordinator: SelectionNavigationCoordinator

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        session.initialize(intent.toRuntimeConfiguration())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (maybeForwardToPhotopicker(intent)) {
            return
        }
        session.initialize(intent.toRuntimeConfiguration())
        enableEdgeToEdge()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                val event = sessionResult.awaitResult()
                when (event) {
                    ResultEvent.Cancelled -> finishSession()
                    is ResultEvent.Success -> finishSessionWithIntent(event.intent)
                }
            }
        }

        setContent {
            CompositionLocalProvider(
                LocalSlotRenderer provides pluginManager,
                LocalSelection provides selection,
                LocalRuntimeConfiguration provides session.state,
                LocalUserMonitor provides userMonitor,
            ) {
                FilesTheme {
                    FilesLayout(type = session.state.type, onPickerDismiss = ::finishSession) {
                        FilesScreen(pluginManager, navigator)
                    }
                }
            }
        }
    }

    /**
     * Checks whether an incoming ACTION_GET_CONTENT intent should be routed to Photopicker instead
     * of being handled by FilesApp.
     */
    private fun maybeForwardToPhotopicker(intent: Intent): Boolean {
        if (intent.action != Intent.ACTION_GET_CONTENT) {
            return false
        }

        val photopickerComponentName =
            getPhotopickerGetContentComponentNameForType(packageManager, intent.type)
                ?: return false

        // Photopicker has an entry point to navigate back to FilesApp.
        // In the event the user originated from Photopicker, we do not want to send them back.
        val referredFromPhotopicker = referrer?.host == photopickerComponentName.packageName
        if (referredFromPhotopicker || !shouldForwardIntentToPhotopicker(intent)) {
            return false
        }

        // Forward intent to Photopicker.
        intent.apply {
            addFlags(Intent.FLAG_ACTIVITY_FORWARD_RESULT)
            addFlags(Intent.FLAG_ACTIVITY_PREVIOUS_IS_TOP)
            setComponent(photopickerComponentName)
        }
        startActivity(intent)
        finish()
        return true
    }

    private fun finishSession() {
        setResult(RESULT_CANCELED)
        finish()
    }

    private fun finishSessionWithIntent(intent: Intent) {
        setResult(RESULT_OK, intent)
        finish()
    }
}

/** A top-level layout component that selects the appropriate shell based on the [SessionType]. */
@Composable
private fun FilesLayout(
    type: SessionType,
    onPickerDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    when (type) {
        SessionType.OpenDocument,
        SessionType.CreateDocument,
        SessionType.GetContent,
        SessionType.OpenDocumentTree -> {
            PickerLayout(onDismiss = onPickerDismiss, content = content)
        }
        SessionType.Manager,
        SessionType.Viewer -> {
            ManagerLayout(content = content)
        }
    }
}
