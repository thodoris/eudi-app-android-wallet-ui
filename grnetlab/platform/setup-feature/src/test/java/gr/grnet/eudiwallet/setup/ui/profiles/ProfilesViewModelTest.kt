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

package gr.grnet.eudiwallet.setup.ui.profiles

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchPartialState
import gr.grnet.eudiwallet.setup.ui.profiles.FakeProfilesInteractor.Companion.PROFILES
import gr.grnet.eudiwallet.setup.ui.profiles.model.ServerMark
import gr.grnet.eudiwallet.setup.ui.profiles.model.ServerUi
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

@OptIn(ExperimentalCoroutinesApi::class)
class ProfilesViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor = FakeProfilesInteractor()
    private val store = ViewModelStore()
    private lateinit var viewModel: ProfilesViewModel

    @Before
    fun before() {
        viewModel = ProfilesViewModel(interactor)
        store.put("profiles", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `the screen starts with this build's profiles`() {
        assertEquals(PROFILES, viewModel.viewState.value.profiles)
    }

    @Test
    fun `back pops the screen`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.Pop)

            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }

    @Test
    fun `selecting another profile switches to it, once, and the screen waits for the restart`() {
        repeat(2) { viewModel.handleEvents(Event.ProfileSelected(PROFILES[1])) }
        coroutineRule.testScope.runCurrent()

        assertEquals(listOf("switchTo second"), interactor.switch.calls)
        assertTrue(viewModel.viewState.value.isSwitching)
        assertNull(viewModel.viewState.value.switchError)
    }

    @Test
    fun `back does nothing while a switch runs`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.ProfileSelected(PROFILES[1]))
            viewModel.handleEvents(Event.Pop)
            coroutineRule.testScope.runCurrent()

            expectNoEvents()
        }
    }

    @Test
    fun `selecting the active profile does nothing`() {
        viewModel.handleEvents(Event.ProfileSelected(PROFILES[0]))
        coroutineRule.testScope.runCurrent()

        assertEquals(emptyList<String>(), interactor.switch.calls)
        assertFalse(viewModel.viewState.value.isSwitching)
    }

    @Test
    fun `a switch that fails shows its error, and closing it ends the app`() {
        interactor.switch.result = ProfileSwitchPartialState.Failure("disk full")
        viewModel.handleEvents(Event.ProfileSelected(PROFILES[1]))
        coroutineRule.testScope.runCurrent()

        assertFalse(viewModel.viewState.value.isSwitching)
        assertEquals("disk full", viewModel.viewState.value.switchError)

        viewModel.handleEvents(Event.SwitchErrorClosed)
        assertEquals(listOf("switchTo second", "endProcess"), interactor.switch.calls)
    }

    @Test
    fun `nothing is asked until the check is, and then once at a time`() {
        coroutineRule.testScope.runCurrent()
        assertEquals(0, interactor.checks)

        repeat(2) { viewModel.handleEvents(Event.CheckServers) }
        coroutineRule.testScope.runCurrent()

        assertEquals(1, interactor.checks)
        assertTrue(viewModel.viewState.value.isChecking)
    }

    @Test
    fun `the answers show as they come, and stay when the check has ended`() {
        val server = ServerUi("one.test", ServerMark.GOOD, "Answers")
        viewModel.handleEvents(Event.CheckServers)

        interactor.answers.trySend(listOf(server.copy(mark = ServerMark.ASKING))).getOrThrow()
        coroutineRule.testScope.runCurrent()
        assertEquals(listOf(ServerMark.ASKING), viewModel.viewState.value.servers.map { it.mark })

        interactor.answers.trySend(listOf(server)).getOrThrow()
        interactor.answers.close()
        coroutineRule.testScope.runCurrent()
        assertEquals(listOf(server), viewModel.viewState.value.servers)
        assertFalse(viewModel.viewState.value.isChecking)
    }

    @Test
    fun `leaving the screen stops the check`() {
        viewModel.handleEvents(Event.CheckServers)
        coroutineRule.testScope.runCurrent()

        store.clear()
        coroutineRule.testScope.runCurrent()

        assertTrue(interactor.answers.trySend(emptyList()).isClosed)
    }

    @Test
    fun `no check starts while a switch runs`() {
        viewModel.handleEvents(Event.ProfileSelected(PROFILES[1]))
        viewModel.handleEvents(Event.CheckServers)
        coroutineRule.testScope.runCurrent()

        assertEquals(0, interactor.checks)
    }

    @Test
    fun `the explanation opens and closes`() {
        viewModel.handleEvents(Event.ExplanationOpened)
        assertTrue(viewModel.viewState.value.isExplained)

        viewModel.handleEvents(Event.ExplanationClosed)
        assertFalse(viewModel.viewState.value.isExplained)
    }
}
