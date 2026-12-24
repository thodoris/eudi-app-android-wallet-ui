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

package gr.grnet.eudiwallet.demos.ui.demos

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.demos.FakeDemosInteractor
import gr.grnet.eudiwallet.demos.FakeDemosInteractor.Companion.CARD_ROW
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DemosViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor = FakeDemosInteractor()
    private val store = ViewModelStore()
    private lateinit var viewModel: DemosViewModel

    @Before
    fun before() {
        viewModel = DemosViewModel(interactor)
        store.put("demos", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `the list is read again when it shows, as the language may have changed`() {
        assertEquals(State(listOf(CARD_ROW)), viewModel.viewState.value)
        val greek = CARD_ROW.copy(title = "Δείξτε μια κάρτα")
        interactor.rows = listOf(greek)

        viewModel.handleEvents(Event.Shown)

        assertEquals(State(listOf(greek)), viewModel.viewState.value)
    }

    @Test
    fun `a demo opens its screen, and back leaves the list`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.DemoSelected("card"))
            assertEquals(Effect.Navigation.SwitchScreen("GRNETLAB_DEMO?demoId=card"), awaitItem())

            viewModel.handleEvents(Event.Pop)
            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }
}
