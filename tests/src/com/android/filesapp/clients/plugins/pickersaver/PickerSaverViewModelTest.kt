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

package com.android.filesapp.clients.plugins.pickersaver

import android.net.Uri
import android.os.UserHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.filesapp.R
import com.android.filesapp.clients.shared.configuration.RuntimeConfiguration
import com.android.filesapp.clients.shared.configuration.Session
import com.android.filesapp.clients.shared.configuration.SessionResult
import com.android.filesapp.clients.shared.configuration.SessionType
import com.android.filesapp.clients.shared.localservice.LocalServiceConnector
import com.android.filesapp.clients.shared.navigation.Navigator
import com.android.filesapp.clients.shared.navigation.Route
import com.android.filesapp.clients.shared.selection.Selection
import com.android.filesapp.clients.shared.selection.SelectionState
import com.android.filesapp.clients.shared.user.UserMonitor
import com.android.filesapp.clients.shared.user.UserProfile
import com.android.filesapp.clients.shared.user.UserProfileState
import com.android.filesapp.shared.DataSourceName
import com.android.filesapp.shared.Item
import com.android.filesapp.shared.ItemId
import com.android.filesapp.shared.MimeType
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.CapabilityMatch
import com.android.filesapp.shared.capability.ChildCreatable
import com.android.filesapp.shared.capability.ItemCapabilities
import com.android.filesapp.shared.capability.UriResolvable
import com.android.filesapp.shared.localservice.LoadingResponse
import com.android.filesapp.shared.localservice.LocalService
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class PickerSaverViewModelTest {

    private lateinit var session: Session
    private lateinit var selection: Selection<Item>
    private lateinit var sessionResult: SessionResult
    private lateinit var navigator: Navigator
    private lateinit var localServiceConnector: LocalServiceConnector
    private lateinit var userMonitor: UserMonitor
    private lateinit var viewModel: PickerSaverViewModel

    private val selectionStateFlow = MutableStateFlow(SelectionState<Item>())
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        session = Session()
        selection = mock {
            on { state } doReturn selectionStateFlow
            on { match(eq(Capability.URI_RESOLVABLE)) } doReturn flowOf(CapabilityMatch.NoMatch)
        }
        sessionResult = mock()
        navigator = mock { on { primaryRoute } doReturn MutableStateFlow(null) }
        localServiceConnector = mock { on { service } doReturn MutableStateFlow(null) }
        val fakeHandle = mock<UserHandle>()
        val fakeProfile = mock<UserProfile> { on { handle } doReturn fakeHandle }
        val fakeState = UserProfileState(fakeProfile, emptyList())
        userMonitor = mock { on { state } doReturn MutableStateFlow(fakeState) }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.setupEnvironmentAndCreateViewModel(
        sessionType: SessionType = SessionType.GetContent,
        title: String? = null,
        mimeTypes: Set<String> = emptySet(),
        itemCapabilities: ItemCapabilities = ItemCapabilities.NONE,
        directoryResponse: LoadingResponse<Item>? = null,
        activeRoute: Route? = null,
    ): PickerSaverViewModel {
        if (
            directoryResponse != null ||
                itemCapabilities != ItemCapabilities.NONE ||
                activeRoute != null
        ) {
            val resolvedResponse =
                directoryResponse
                    ?: LoadingResponse.Success(
                        mock<Item> { on { capabilities } doReturn itemCapabilities }
                    )
            val mockService = mock<LocalService>()
            whenever(mockService.resolve(any(), any())).thenReturn(flowOf(resolvedResponse))
            localServiceConnector = mock { on { service } doReturn MutableStateFlow(mockService) }
            navigator = mock {
                on { primaryRoute } doReturn
                    MutableStateFlow(
                        activeRoute ?: Route.Directory(ItemId(DataSourceName("test"), "123", 0))
                    )
            }
        }
        session.initialize(
            RuntimeConfiguration(type = sessionType, title = title, mimeTypes = mimeTypes)
        )
        val vm =
            PickerSaverViewModel(
                session,
                selection,
                sessionResult,
                navigator,
                localServiceConnector,
                userMonitor,
            )

        backgroundScope.launch { vm.isPrimaryActionEnabled.collect {} }
        if (sessionType == SessionType.CreateDocument) {
            backgroundScope.launch { vm.fileName.collect {} }
            backgroundScope.launch { vm.fileNameError.collect {} }
        }
        testScheduler.runCurrent()

        return vm
    }

    @Test
    fun isPrimaryActionEnabled_getContent_noUriResolvable_isFalse() = runTest {
        whenever(selection.match(Capability.URI_RESOLVABLE))
            .thenReturn(flowOf(CapabilityMatch.NoMatch))
        viewModel = setupEnvironmentAndCreateViewModel()

        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun isPrimaryActionEnabled_getContent_uriResolvableMatch_isTrue() = runTest {
        val mockItem = mock<Item>()
        whenever(selection.match(Capability.URI_RESOLVABLE))
            .thenReturn(
                flowOf(CapabilityMatch.Match(listOf(mockItem to UriResolvable { Uri.EMPTY })))
            )
        viewModel = setupEnvironmentAndCreateViewModel()

        assertThat(viewModel.isPrimaryActionEnabled.value).isTrue()
    }

    @Test
    fun onPrimaryActionClick_getContent_callsFinishWithUriResolvers() = runTest {
        viewModel = setupEnvironmentAndCreateViewModel()
        val resolvable = UriResolvable { Uri.EMPTY }
        val mockItem =
            mock<Item> {
                on { capabilities } doReturn ItemCapabilities.with(uriResolvable = resolvable)
            }
        selectionStateFlow.value = SelectionState(items = setOf(mockItem))

        viewModel.onPrimaryActionClick()

        verify(sessionResult).finishWithUriResolvers(eq(listOf(resolvable)), eq(false))
    }

    @Test
    fun onSecondaryActionClick_callsCancel() = runTest {
        viewModel = setupEnvironmentAndCreateViewModel()
        viewModel.onSecondaryActionClick()
        verify(sessionResult).cancel()
    }

    @Test
    fun fileNameError_emptyString_returnsErrorStringRes() = runTest {
        viewModel = setupEnvironmentAndCreateViewModel(SessionType.CreateDocument)

        viewModel.setFileName("")
        assertThat(viewModel.fileNameError.value).isEqualTo(R.string.file_name_error_empty)
    }

    @Test
    fun fileNameError_emptyStringBeforeInteraction_returnsNull() = runTest {
        viewModel = setupEnvironmentAndCreateViewModel(SessionType.CreateDocument)

        assertThat(viewModel.fileNameError.value).isNull()
    }

    @Test
    fun createDocumentState_initializesWithSessionTitleAndUpdatesOnSetFileName() = runTest {
        viewModel =
            setupEnvironmentAndCreateViewModel(SessionType.CreateDocument, title = "doc.txt")

        assertThat(viewModel.createDocumentState.value.fileName).isEqualTo("doc.txt")
        assertThat(viewModel.createDocumentState.value.hasInteracted).isFalse()

        viewModel.setFileName("new_doc.txt")
        assertThat(viewModel.createDocumentState.value.fileName).isEqualTo("new_doc.txt")
        assertThat(viewModel.createDocumentState.value.hasInteracted).isTrue()
    }

    @Test
    fun fileNameError_validString_returnsNull() = runTest {
        viewModel = setupEnvironmentAndCreateViewModel(SessionType.CreateDocument)

        viewModel.setFileName("my_file.txt")
        assertThat(viewModel.fileNameError.value).isNull()
    }

    @Test
    fun onPrimaryActionClick_createDocument_createsChildAndFinishesSession() = runTest {
        val mockResolvable = mock<UriResolvable>()
        val createdItem =
            mock<Item> {
                on { capabilities } doReturn ItemCapabilities.with(uriResolvable = mockResolvable)
            }
        val childCreatable =
            mock<ChildCreatable> {
                onBlocking { create(eq("doc.txt"), any()) } doReturn Result.success(createdItem)
            }
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.CreateDocument,
                title = "doc.txt",
                mimeTypes = setOf("text/plain"),
                itemCapabilities = ItemCapabilities.with(childCreatable = childCreatable),
            )

        viewModel.onPrimaryActionClick()

        verify(childCreatable).create("doc.txt", MimeType.File.Type("text", "plain"))
        verify(sessionResult).finishWithUriResolvers(eq(listOf(mockResolvable)), eq(false))
    }

    @Test
    fun onPrimaryActionClick_createDocument_wildcardMimeType_usesOctetStream() = runTest {
        val mockResolvable = mock<UriResolvable>()
        val createdItem =
            mock<Item> {
                on { capabilities } doReturn ItemCapabilities.with(uriResolvable = mockResolvable)
            }
        val childCreatable =
            mock<ChildCreatable> {
                onBlocking { create(eq("doc.txt"), any()) } doReturn Result.success(createdItem)
            }
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.CreateDocument,
                title = "doc.txt",
                mimeTypes = setOf("*/*"),
                itemCapabilities = ItemCapabilities.with(childCreatable = childCreatable),
            )

        viewModel.onPrimaryActionClick()

        verify(childCreatable).create("doc.txt", MimeType.File.Type("application", "octet-stream"))
        verify(sessionResult).finishWithUriResolvers(eq(listOf(mockResolvable)), eq(false))
    }

    @Test
    fun onPrimaryActionClick_createDocument_createFails_setsSaveErrorInFileNameError() = runTest {
        val childCreatable =
            mock<ChildCreatable> {
                onBlocking { create(eq("doc.txt"), any()) } doReturn
                    Result.failure(Exception("Create failed"))
            }
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.CreateDocument,
                title = "doc.txt",
                itemCapabilities = ItemCapabilities.with(childCreatable = childCreatable),
            )

        viewModel.onPrimaryActionClick()

        verify(sessionResult, never()).finishWithUriResolvers(any(), any())
        assertThat(viewModel.fileNameError.value).isEqualTo(R.string.save_error)
    }

    @Test
    fun setFileName_clearsCustomError() = runTest {
        val childCreatable =
            mock<ChildCreatable> {
                onBlocking { create(eq("doc.txt"), any()) } doReturn
                    Result.failure(Exception("Create failed"))
            }
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.CreateDocument,
                title = "doc.txt",
                itemCapabilities = ItemCapabilities.with(childCreatable = childCreatable),
            )

        viewModel.onPrimaryActionClick()
        assertThat(viewModel.fileNameError.value).isEqualTo(R.string.save_error)

        viewModel.setFileName("another_name.txt")
        assertThat(viewModel.fileNameError.value).isNull()
    }

    @Test
    fun isPrimaryActionEnabled_createDocument_validDirectoryAndFileName_isTrue() = runTest {
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.CreateDocument,
                title = "doc.txt",
                itemCapabilities = ItemCapabilities.with(childCreatable = mock()),
            )

        assertThat(viewModel.isPrimaryActionEnabled.value).isTrue()
    }

    @Test
    fun isPrimaryActionEnabled_createDocument_noChildCreatableCapability_isFalse() = runTest {
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.CreateDocument,
                title = "doc.txt",
                itemCapabilities = ItemCapabilities.NONE,
            )

        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun isPrimaryActionEnabled_createDocument_emptyFileName_isFalse() = runTest {
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.CreateDocument,
                title = "",
                itemCapabilities = ItemCapabilities.with(childCreatable = mock()),
            )

        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun isPrimaryActionEnabled_createDocument_emptyFileNameAfterInteraction_isFalse() = runTest {
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.CreateDocument,
                title = "doc.txt",
                itemCapabilities = ItemCapabilities.with(childCreatable = mock()),
            )
        assertThat(viewModel.isPrimaryActionEnabled.value).isTrue()

        viewModel.setFileName("")
        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun isPrimaryActionEnabled_createDocument_directoryNotSuccess_isFalse() = runTest {
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.CreateDocument,
                title = "doc.txt",
                directoryResponse = LoadingResponse.Loading(),
            )

        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun fileName_initializesWithSessionTitle() = runTest {
        viewModel =
            setupEnvironmentAndCreateViewModel(SessionType.CreateDocument, title = "doc.txt")

        assertThat(viewModel.fileName.value).isEqualTo("doc.txt")
    }

    @Test
    fun fileName_nullSessionTitle_initializesWithEmptyString() = runTest {
        viewModel = setupEnvironmentAndCreateViewModel(SessionType.CreateDocument, title = null)

        assertThat(viewModel.fileName.value).isEmpty()
    }

    @Test
    fun fileName_updatesWhenSetFileNameCalled() = runTest {
        viewModel =
            setupEnvironmentAndCreateViewModel(SessionType.CreateDocument, title = "doc.txt")

        viewModel.setFileName("updated_doc.txt")
        assertThat(viewModel.fileName.value).isEqualTo("updated_doc.txt")
    }

    @Test
    fun isPrimaryActionEnabled_createDocument_directoryError_isFalse() = runTest {
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.CreateDocument,
                title = "doc.txt",
                directoryResponse = LoadingResponse.Error(Exception("Failed to load directory")),
            )

        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun isPrimaryActionEnabled_openDocumentTree_withUriResolvable_isTrue() = runTest {
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.OpenDocumentTree,
                itemCapabilities = ItemCapabilities.with(uriResolvable = mock()),
            )

        assertThat(viewModel.isPrimaryActionEnabled.value).isTrue()
    }

    @Test
    fun isPrimaryActionEnabled_openDocumentTree_withoutUriResolvable_isFalse() = runTest {
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.OpenDocumentTree,
                itemCapabilities = ItemCapabilities.NONE,
            )

        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun isPrimaryActionEnabled_openDocumentTree_loading_isFalse() = runTest {
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.OpenDocumentTree,
                directoryResponse = LoadingResponse.Loading(),
            )

        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun onPrimaryActionClick_openDocumentTree_callsFinishWithUriResolvers() = runTest {
        val mockResolvable = mock<UriResolvable>()
        viewModel =
            setupEnvironmentAndCreateViewModel(
                sessionType = SessionType.OpenDocumentTree,
                itemCapabilities = ItemCapabilities.with(uriResolvable = mockResolvable),
            )

        viewModel.onPrimaryActionClick()

        verify(sessionResult).finishWithUriResolvers(eq(listOf(mockResolvable)), eq(false))
    }
}
