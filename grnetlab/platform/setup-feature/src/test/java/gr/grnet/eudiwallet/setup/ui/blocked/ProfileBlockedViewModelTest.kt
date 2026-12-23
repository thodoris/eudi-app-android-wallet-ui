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

package gr.grnet.eudiwallet.setup.ui.blocked

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.setup.interactor.SwitchRoutePartialState
import gr.grnet.eudiwallet.setup.ui.blocked.FakeProfileBlockedInteractor.Companion.PROFILES
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileBlockedViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val store = ViewModelStore()
    private val interactor = FakeProfileBlockedInteractor()
    private lateinit var viewModel: ProfileBlockedViewModel

    @Before
    fun before() {
        viewModel = ProfileBlockedViewModel(interactor)
        store.put("blocked", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `the screen names the stored profile`() {
        assertEquals("we-build", viewModel.viewState.value.storedProfileId)
    }

    @Test
    fun `Close finishes the app`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.Close)

            assertEquals(Effect.Navigation.Finish, awaitItem())
        }
    }

    @Test
    fun `the screen lists the profiles of this build`() {
        assertEquals(PROFILES, viewModel.viewState.value.profiles)
    }

    @Test
    fun `a selected profile asks to confirm its switch, which leads into it`() = coroutineRule.runTest {
        viewModel.handleEvents(Event.ProfileSelected(PROFILES[1]))
        assertEquals(PROFILES[1], viewModel.viewState.value.switchTarget)

        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.SwitchConfirmed)

            assertEquals(Effect.Navigation.SwitchScreen("switch route to upstream-dev"), awaitItem())
        }
        assertNull(viewModel.viewState.value.switchTarget)
    }

    @Test
    fun `a dismissed sheet switches nothing`() {
        viewModel.handleEvents(Event.ProfileSelected(PROFILES[0]))
        viewModel.handleEvents(Event.SwitchDismissed)

        assertNull(viewModel.viewState.value.switchTarget)
    }

    @Test
    fun `a switch that cannot start shows its error, and closing it returns to the screen`() {
        interactor.switchFailure = SwitchRoutePartialState.Failure("no PIN store")
        viewModel.handleEvents(Event.ProfileSelected(PROFILES[1]))
        viewModel.handleEvents(Event.SwitchConfirmed)
        coroutineRule.testScope.runCurrent()

        assertEquals("no PIN store", viewModel.viewState.value.switchError)
        assertNull(viewModel.viewState.value.switchTarget)

        viewModel.handleEvents(Event.SwitchErrorClosed)
        assertNull(viewModel.viewState.value.switchError)
    }

    @Test
    fun `an earlier switch's error does not come back behind the next one`() {
        interactor.switchFailure = SwitchRoutePartialState.Failure("no PIN store")
        viewModel.handleEvents(Event.ProfileSelected(PROFILES[1]))
        viewModel.handleEvents(Event.SwitchConfirmed)
        coroutineRule.testScope.runCurrent()
        assertEquals("no PIN store", viewModel.viewState.value.switchError)

        interactor.switchFailure = null
        viewModel.handleEvents(Event.ProfileSelected(PROFILES[1]))
        viewModel.handleEvents(Event.SwitchConfirmed)
        coroutineRule.testScope.runCurrent()

        assertNull(viewModel.viewState.value.switchError)
    }
}
