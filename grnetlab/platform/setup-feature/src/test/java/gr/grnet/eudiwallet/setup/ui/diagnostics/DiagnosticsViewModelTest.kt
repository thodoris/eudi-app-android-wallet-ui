/*
 * Copyright (c) 2026 GRNET
 *
 * Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
 * Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
 * except in compliance with the Licence.
 *
 * You may obtain a copy of the Licence at:
 * https://joinup.ec.europa.eu/software/page/eupl
 *
 * Unless required by applicable law or agreed to in writing, software distributed under
 * the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF
 * ANY KIND, either express or implied. See the Licence for the specific language
 * governing permissions and limitations under the Licence.
 */

package gr.grnet.eudiwallet.setup.ui.diagnostics

import android.net.Uri
import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.setup.interactor.AboutWalletPartialState
import gr.grnet.eudiwallet.setup.ui.diagnostics.FakeDiagnosticsInteractor.Companion.card
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock

@OptIn(ExperimentalCoroutinesApi::class)
class DiagnosticsViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor = FakeDiagnosticsInteractor()
    private val store = ViewModelStore()
    private lateinit var viewModel: DiagnosticsViewModel

    @Before
    fun before() {
        viewModel = DiagnosticsViewModel(interactor)
        store.put("diagnostics", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `Init reads the card and then shows it`() {
        viewModel.handleEvents(Event.Init)
        assertTrue(viewModel.viewState.value.isLoading)
        assertNull(viewModel.viewState.value.about)

        coroutineRule.testScope.runCurrent()

        assertFalse(viewModel.viewState.value.isLoading)
        assertEquals(card("StrongBox"), viewModel.viewState.value.about)
    }

    @Test
    fun `a card that cannot be read shows the error, and Retry reads it again`() {
        interactor.about = AboutWalletPartialState.Failure("broken")
        viewModel.handleEvents(Event.Init)
        coroutineRule.testScope.runCurrent()
        assertEquals("broken", viewModel.viewState.value.error)

        interactor.about = AboutWalletPartialState.Success(card("StrongBox"))
        viewModel.handleEvents(Event.Retry)
        coroutineRule.testScope.runCurrent()

        assertEquals(2, interactor.reads)
        assertNull(viewModel.viewState.value.error)
        assertEquals(card("StrongBox"), viewModel.viewState.value.about)
    }

    @Test
    fun `Check again keeps the card until the check has finished, and runs one check at a time`() {
        viewModel.handleEvents(Event.Init)
        coroutineRule.testScope.runCurrent()

        viewModel.handleEvents(Event.CheckKeysAgain)
        viewModel.handleEvents(Event.CheckKeysAgain)
        coroutineRule.testScope.runCurrent()
        assertTrue(viewModel.viewState.value.isCheckingKeys)
        assertEquals(card("StrongBox"), viewModel.viewState.value.about)
        assertEquals(1, interactor.checks)

        interactor.checked.complete(AboutWalletPartialState.Success(card("The TEE")))
        coroutineRule.testScope.runCurrent()

        assertFalse(viewModel.viewState.value.isCheckingKeys)
        assertEquals(card("The TEE"), viewModel.viewState.value.about)
    }

    @Test
    fun `a card that cannot be read after a check gives way to the error`() {
        viewModel.handleEvents(Event.Init)
        viewModel.handleEvents(Event.CheckKeysAgain)
        interactor.checked.complete(AboutWalletPartialState.Failure("broken"))
        coroutineRule.testScope.runCurrent()

        assertNull(viewModel.viewState.value.about)
        assertEquals("broken", viewModel.viewState.value.error)
    }

    @Test
    fun `a load that ends while a check runs leaves the check running`() {
        viewModel.handleEvents(Event.Init)
        coroutineRule.testScope.runCurrent()
        viewModel.handleEvents(Event.CheckKeysAgain)
        coroutineRule.testScope.runCurrent()

        viewModel.handleEvents(Event.Retry)
        coroutineRule.testScope.runCurrent()

        assertFalse(viewModel.viewState.value.isLoading)
        assertTrue(viewModel.viewState.value.isCheckingKeys)
    }

    @Test
    fun `a check that ends while a load runs leaves the load running`() {
        viewModel.handleEvents(Event.Init)
        coroutineRule.testScope.runCurrent()
        viewModel.handleEvents(Event.CheckKeysAgain)
        val read = CompletableDeferred<Unit>().also { interactor.readGate = it }
        viewModel.handleEvents(Event.Retry)
        coroutineRule.testScope.runCurrent()

        interactor.checked.complete(AboutWalletPartialState.Success(card("The TEE")))
        coroutineRule.testScope.runCurrent()
        assertFalse(viewModel.viewState.value.isCheckingKeys)
        assertTrue(viewModel.viewState.value.isLoading)

        read.complete(Unit)
        coroutineRule.testScope.runCurrent()
        assertFalse(viewModel.viewState.value.isLoading)
    }

    @Test
    fun `sharing the log hands over its files`() = coroutineRule.runTest {
        val file = mock<Uri>()
        interactor.logFiles = listOf(file)

        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.ShareLog)

            assertEquals(Effect.ShareFiles(listOf(file)), awaitItem())
        }
    }

    @Test
    fun `a log without files shares nothing`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.ShareLog)
            coroutineRule.testScope.runCurrent()

            expectNoEvents()
        }
    }

    @Test
    fun `back pops the screen`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.Pop)

            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }
}
