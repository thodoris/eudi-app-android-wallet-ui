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

package gr.grnet.eudiwallet.setup.ui.setup

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.setup.interactor.AboutWalletPartialState
import gr.grnet.eudiwallet.setup.interactor.SetupInteractor
import gr.grnet.eudiwallet.setup.ui.setup.model.AboutWalletUi
import gr.grnet.eudiwallet.setup.ui.setup.model.ProfileUi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SetupViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val profiles = listOf(
        ProfileUi(id = "first", name = "First", isActive = true),
        ProfileUi(id = "second", name = "Second", isActive = false),
    )

    private fun card(newKeys: String) = AboutWalletUi(
        activeProfile = "First",
        issuers = listOf("https://issuer.example"),
        walletProviderHost = "https://provider.example",
        newKeys = newKeys,
        canCheckKeysAgain = true,
    )

    /** Returns [about] when read; "Check again" waits until the test completes [checked]. */
    private inner class FakeInteractor : SetupInteractor {
        var about: AboutWalletPartialState = AboutWalletPartialState.Success(card("StrongBox"))
        val checked = CompletableDeferred<AboutWalletPartialState>()
        var reads = 0
        var checks = 0

        override fun getProfiles(): List<ProfileUi> = profiles

        override suspend fun getAboutWallet(): AboutWalletPartialState {
            reads++
            return about
        }

        override suspend fun checkKeysAgain(): AboutWalletPartialState {
            checks++
            return checked.await()
        }
    }

    private val interactor = FakeInteractor()
    private val store = ViewModelStore()
    private lateinit var viewModel: SetupViewModel

    @Before
    fun before() {
        viewModel = SetupViewModel(interactor)
        store.put("setup", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `Init lists the profiles and then shows the card`() {
        viewModel.handleEvents(Event.Init)
        assertTrue(viewModel.viewState.value.isLoading)
        assertEquals(profiles, viewModel.viewState.value.profiles)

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
    fun `back pops the screen`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.Pop)

            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }
}
