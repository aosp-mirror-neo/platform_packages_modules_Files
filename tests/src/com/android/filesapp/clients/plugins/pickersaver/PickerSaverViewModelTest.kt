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
import com.android.filesapp.shared.capability.Capability
import com.android.filesapp.shared.capability.CapabilityMatch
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
        selection = mock { on { state } doReturn selectionStateFlow }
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

    private fun createViewModel(
        sessionType: SessionType = SessionType.GetContent,
        title: String? = null,
    ): PickerSaverViewModel {
        session.initialize(RuntimeConfiguration(type = sessionType, title = title))
        return PickerSaverViewModel(
            session,
            selection,
            sessionResult,
            navigator,
            localServiceConnector,
            userMonitor,
        )
    }

    @Test
    fun isPrimaryActionEnabled_getContent_noUriResolvable_isFalse() = runTest {
        whenever(selection.match(Capability.URI_RESOLVABLE))
            .thenReturn(flowOf(CapabilityMatch.NoMatch))
        viewModel = createViewModel()

        // Collect to evaluate stateIn
        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }
        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun isPrimaryActionEnabled_getContent_uriResolvableMatch_isTrue() = runTest {
        val mockItem = mock<Item>()
        whenever(selection.match(Capability.URI_RESOLVABLE))
            .thenReturn(
                flowOf(CapabilityMatch.Match(listOf(mockItem to UriResolvable { Uri.EMPTY })))
            )
        viewModel = createViewModel()

        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }
        assertThat(viewModel.isPrimaryActionEnabled.value).isTrue()
    }

    @Test
    fun onPrimaryActionClick_getContent_callsFinishWithUriResolvers() = runTest {
        viewModel = createViewModel()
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
    fun onSecondaryActionClick_callsCancel() {
        viewModel = createViewModel()
        viewModel.onSecondaryActionClick()
        verify(sessionResult).cancel()
    }

    @Test
    fun fileNameError_emptyString_returnsErrorStringRes() = runTest {
        viewModel = createViewModel(SessionType.CreateDocument)
        backgroundScope.launch(testDispatcher) { viewModel.fileNameError.collect {} }

        viewModel.setFileName("")
        assertThat(viewModel.fileNameError.value).isEqualTo(R.string.file_name_error_empty)
    }

    @Test
    fun fileNameError_emptyStringBeforeInteraction_returnsNull() = runTest {
        viewModel = createViewModel(SessionType.CreateDocument)
        backgroundScope.launch(testDispatcher) { viewModel.fileNameError.collect {} }

        assertThat(viewModel.fileNameError.value).isNull()
    }

    @Test
    fun createDocumentState_initializesWithSessionTitleAndUpdatesOnSetFileName() = runTest {
        viewModel = createViewModel(SessionType.CreateDocument, title = "doc.txt")
        backgroundScope.launch(testDispatcher) { viewModel.createDocumentState.collect {} }

        assertThat(viewModel.createDocumentState.value.fileName).isEqualTo("doc.txt")
        assertThat(viewModel.createDocumentState.value.hasInteracted).isFalse()

        viewModel.setFileName("new_doc.txt")
        assertThat(viewModel.createDocumentState.value.fileName).isEqualTo("new_doc.txt")
        assertThat(viewModel.createDocumentState.value.hasInteracted).isTrue()
    }

    @Test
    fun fileNameError_validString_returnsNull() = runTest {
        viewModel = createViewModel(SessionType.CreateDocument)
        backgroundScope.launch(testDispatcher) { viewModel.fileNameError.collect {} }

        viewModel.setFileName("my_file.txt")
        assertThat(viewModel.fileNameError.value).isNull()
    }

    private fun setupCreateDocumentEnvironment(
        itemCapabilities: ItemCapabilities = ItemCapabilities.NONE,
        directoryResponse: LoadingResponse<Item>? = null,
        title: String,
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
                MutableStateFlow(Route.Directory(ItemId(DataSourceName("test"), "123", 0)))
        }
        viewModel = createViewModel(SessionType.CreateDocument, title = title)
    }

    @Test
    fun isPrimaryActionEnabled_createDocument_validDirectoryAndFileName_isTrue() = runTest {
        setupCreateDocumentEnvironment(
            itemCapabilities = ItemCapabilities.with(childCreatable = mock()),
            title = "doc.txt",
        )
        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }

        assertThat(viewModel.isPrimaryActionEnabled.value).isTrue()
    }

    @Test
    fun isPrimaryActionEnabled_createDocument_noChildCreatableCapability_isFalse() = runTest {
        setupCreateDocumentEnvironment(itemCapabilities = ItemCapabilities.NONE, title = "doc.txt")
        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }

        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun isPrimaryActionEnabled_createDocument_emptyFileName_isFalse() = runTest {
        setupCreateDocumentEnvironment(
            itemCapabilities = ItemCapabilities.with(childCreatable = mock()),
            title = "",
        )
        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }

        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun isPrimaryActionEnabled_createDocument_emptyFileNameAfterInteraction_isFalse() = runTest {
        setupCreateDocumentEnvironment(
            itemCapabilities = ItemCapabilities.with(childCreatable = mock()),
            title = "doc.txt",
        )
        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }
        assertThat(viewModel.isPrimaryActionEnabled.value).isTrue()

        viewModel.setFileName("")
        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun isPrimaryActionEnabled_createDocument_directoryNotSuccess_isFalse() = runTest {
        setupCreateDocumentEnvironment(
            directoryResponse = LoadingResponse.Loading(),
            title = "doc.txt",
        )
        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }

        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun fileName_initializesWithSessionTitle() = runTest {
        viewModel = createViewModel(SessionType.CreateDocument, title = "doc.txt")
        backgroundScope.launch(testDispatcher) { viewModel.fileName.collect {} }

        assertThat(viewModel.fileName.value).isEqualTo("doc.txt")
    }

    @Test
    fun fileName_nullSessionTitle_initializesWithEmptyString() = runTest {
        viewModel = createViewModel(SessionType.CreateDocument, title = null)
        backgroundScope.launch(testDispatcher) { viewModel.fileName.collect {} }

        assertThat(viewModel.fileName.value).isEmpty()
    }

    @Test
    fun fileName_updatesWhenSetFileNameCalled() = runTest {
        viewModel = createViewModel(SessionType.CreateDocument, title = "doc.txt")
        backgroundScope.launch(testDispatcher) { viewModel.fileName.collect {} }

        viewModel.setFileName("updated_doc.txt")
        assertThat(viewModel.fileName.value).isEqualTo("updated_doc.txt")
    }

    @Test
    fun isPrimaryActionEnabled_createDocument_directoryError_isFalse() = runTest {
        setupCreateDocumentEnvironment(
            directoryResponse = LoadingResponse.Error(Exception("Failed to load directory")),
            title = "doc.txt",
        )
        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }

        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    private fun setupOpenDocumentTreeEnvironment(
        itemCapabilities: ItemCapabilities = ItemCapabilities.NONE,
        directoryResponse: LoadingResponse<Item>? = null,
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
                MutableStateFlow(Route.Directory(ItemId(DataSourceName("test"), "123", 0)))
        }
        viewModel = createViewModel(SessionType.OpenDocumentTree)
    }

    @Test
    fun isPrimaryActionEnabled_openDocumentTree_withUriResolvable_isTrue() = runTest {
        setupOpenDocumentTreeEnvironment(
            itemCapabilities = ItemCapabilities.with(uriResolvable = mock())
        )
        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }

        assertThat(viewModel.isPrimaryActionEnabled.value).isTrue()
    }

    @Test
    fun isPrimaryActionEnabled_openDocumentTree_withoutUriResolvable_isFalse() = runTest {
        setupOpenDocumentTreeEnvironment(itemCapabilities = ItemCapabilities.NONE)
        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }

        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun isPrimaryActionEnabled_openDocumentTree_loading_isFalse() = runTest {
        setupOpenDocumentTreeEnvironment(directoryResponse = LoadingResponse.Loading())
        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }

        assertThat(viewModel.isPrimaryActionEnabled.value).isFalse()
    }

    @Test
    fun onPrimaryActionClick_openDocumentTree_callsFinishWithUriResolvers() = runTest {
        val mockResolvable = mock<UriResolvable>()
        setupOpenDocumentTreeEnvironment(
            itemCapabilities = ItemCapabilities.with(uriResolvable = mockResolvable)
        )
        backgroundScope.launch(testDispatcher) { viewModel.isPrimaryActionEnabled.collect {} }

        viewModel.onPrimaryActionClick()

        verify(sessionResult).finishWithUriResolvers(eq(listOf(mockResolvable)), eq(false))
    }
}
