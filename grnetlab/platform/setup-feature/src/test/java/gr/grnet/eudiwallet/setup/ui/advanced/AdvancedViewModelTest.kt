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

package gr.grnet.eudiwallet.setup.ui.advanced

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import eu.europa.ec.uilogic.component.ListItemTrailingContentDataUi
import gr.grnet.eudiwallet.setup.ui.advanced.model.AdvancedSwitch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdvancedViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor = FakeAdvancedInteractor()
    private val store = ViewModelStore()
    private lateinit var viewModel: AdvancedViewModel

    private val shownOn: List<AdvancedSwitch>
        get() = viewModel.viewState.value.switches
            .filter { (it.data.trailingContentData as ListItemTrailingContentDataUi.Switch).switchData.isChecked }
            .map { it.switch }

    @Before
    fun before() {
        viewModel = AdvancedViewModel(interactor)
        store.put("advanced", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `the page shows its switches as they are set`() = coroutineRule.runTest {
        interactor.on += AdvancedSwitch.DC_API

        viewModel.handleEvents(Event.Init)
        coroutineRule.testScope.runCurrent()

        assertEquals(AdvancedSwitch.entries, viewModel.viewState.value.switches.map { it.switch })
        assertEquals(listOf(AdvancedSwitch.DC_API), shownOn)
    }

    @Test
    fun `a tapped switch changes and shows its new state`() = coroutineRule.runTest {
        viewModel.handleEvents(Event.Init)
        viewModel.handleEvents(Event.SwitchTapped(AdvancedSwitch.REGISTRATION_CHECK))
        coroutineRule.testScope.runCurrent()

        assertEquals(setOf(AdvancedSwitch.REGISTRATION_CHECK), interactor.on)
        assertEquals(listOf(AdvancedSwitch.REGISTRATION_CHECK), shownOn)
    }

    @Test
    fun `back pops the screen`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.Pop)

            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }

    @Test
    fun `the diagnostics open their screen`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.DiagnosticsSelected)

            assertEquals(Effect.Navigation.SwitchScreen("GRNETLAB_DIAGNOSTICS"), awaitItem())
        }
    }
}
