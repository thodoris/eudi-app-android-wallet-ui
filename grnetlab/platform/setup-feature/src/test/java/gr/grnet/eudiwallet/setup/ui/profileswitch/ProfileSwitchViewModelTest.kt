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

package gr.grnet.eudiwallet.setup.ui.profileswitch

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchInteractor
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchPartialState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileSwitchViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val store = ViewModelStore()
    private val interactor = FakeInteractor()

    private fun viewModel(profileId: String?) =
        ProfileSwitchViewModel(interactor, profileId).also { store.put("switch", it) }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `with a profile id the step switches to it, and waits for the restart`() {
        val viewModel = viewModel("upstream-dev")

        viewModel.setEvent(Event.Init)
        coroutineRule.testScope.runCurrent()

        assertEquals(listOf("switchTo upstream-dev"), interactor.calls)
        assertTrue(viewModel.viewState.value.isLoading)
        assertNull(viewModel.viewState.value.error)
    }

    @Test
    fun `without one the step finishes the pending switch`() {
        viewModel(profileId = null).setEvent(Event.Init)
        coroutineRule.testScope.runCurrent()

        assertEquals(listOf("finishPendingSwitch"), interactor.calls)
    }

    private fun failure(canRetry: Boolean = true, closeEndsProcess: Boolean = false) =
        ProfileSwitchPartialState.Failure("the wallet could not be reset", canRetry, closeEndsProcess)

    @Test
    fun `a failure shows its text with Retry, which runs the switch again`() {
        interactor.result = CompletableDeferred(failure())
        val viewModel = viewModel("upstream-dev")

        viewModel.setEvent(Event.Init)
        coroutineRule.testScope.runCurrent()
        val error = viewModel.viewState.value.error

        assertEquals("the wallet could not be reset", error?.errorSubTitle)
        assertEquals(false, viewModel.viewState.value.isLoading)

        error?.onRetry?.invoke()
        coroutineRule.testScope.runCurrent()
        assertEquals(listOf("switchTo upstream-dev", "switchTo upstream-dev"), interactor.calls)
    }

    @Test
    fun `one switch at a time`() {
        interactor.result = CompletableDeferred()
        val viewModel = viewModel("upstream-dev")

        viewModel.setEvent(Event.Init)
        viewModel.setEvent(Event.Retry)
        coroutineRule.testScope.runCurrent()

        assertEquals(listOf("switchTo upstream-dev"), interactor.calls)
    }

    @Test
    fun `a failure where Retry cannot help shows no Retry`() {
        interactor.result = CompletableDeferred(failure(canRetry = false))
        val viewModel = viewModel("upstream-dev")

        viewModel.setEvent(Event.Init)
        coroutineRule.testScope.runCurrent()

        assertNull(viewModel.viewState.value.error?.onRetry)
    }

    @Test
    fun `Close starts the wallet again at the splash`() = coroutineRule.runTest {
        interactor.result = CompletableDeferred(failure(closeEndsProcess = false))
        val viewModel = viewModel("upstream-dev")
        viewModel.setEvent(Event.Init)
        coroutineRule.testScope.runCurrent()

        viewModel.effect.runFlowTest {
            viewModel.viewState.value.error?.onCancel?.invoke()

            assertEquals(Effect.Navigation.StartAgain, awaitItem())
        }
        assertEquals(listOf("switchTo upstream-dev"), interactor.calls)
    }

    @Test
    fun `Close ends the app when the next start must finish the switch`() {
        interactor.result = CompletableDeferred(failure(closeEndsProcess = true))
        val viewModel = viewModel(profileId = null)
        viewModel.setEvent(Event.Init)
        coroutineRule.testScope.runCurrent()

        viewModel.viewState.value.error?.onCancel?.invoke()
        coroutineRule.testScope.runCurrent()

        assertEquals(listOf("finishPendingSwitch", "endProcess"), interactor.calls)
    }

    private class FakeInteractor : ProfileSwitchInteractor {
        val calls = mutableListOf<String>()
        var result = CompletableDeferred<ProfileSwitchPartialState>(ProfileSwitchPartialState.Restarting)

        override suspend fun switchTo(profileId: String): ProfileSwitchPartialState {
            calls += "switchTo $profileId"
            return result.await()
        }

        override suspend fun finishPendingSwitch(): ProfileSwitchPartialState {
            calls += "finishPendingSwitch"
            return result.await()
        }

        override fun endProcess() {
            calls += "endProcess"
        }
    }
}
