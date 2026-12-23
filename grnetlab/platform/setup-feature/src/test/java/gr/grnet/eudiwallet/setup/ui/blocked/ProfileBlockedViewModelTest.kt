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
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchPartialState
import gr.grnet.eudiwallet.setup.ui.blocked.FakeProfileBlockedInteractor.Companion.PROFILES
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
    fun `a selected profile is switched to, once, and the screen waits for the restart`() {
        repeat(2) { viewModel.handleEvents(Event.ProfileSelected(PROFILES[1])) }
        coroutineRule.testScope.runCurrent()

        assertEquals(listOf("switchTo upstream-dev"), interactor.switch.calls)
        assertTrue(viewModel.viewState.value.isSwitching)
    }

    @Test
    fun `Close does nothing while a switch runs`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.ProfileSelected(PROFILES[1]))
            viewModel.handleEvents(Event.Close)
            coroutineRule.testScope.runCurrent()

            expectNoEvents()
        }
    }

    @Test
    fun `a switch that fails shows its error, and closing it ends the app`() {
        interactor.switch.result = ProfileSwitchPartialState.Failure("disk full")
        viewModel.handleEvents(Event.ProfileSelected(PROFILES[1]))
        coroutineRule.testScope.runCurrent()

        assertFalse(viewModel.viewState.value.isSwitching)
        assertEquals("disk full", viewModel.viewState.value.switchError)

        viewModel.handleEvents(Event.SwitchErrorClosed)
        assertEquals("endProcess", interactor.switch.calls.last())
    }
}
