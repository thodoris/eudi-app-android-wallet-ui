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

package gr.grnet.eudiwallet.demos.ui.demo

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.demos.FakeDemosInteractor
import gr.grnet.eudiwallet.demos.FakeDemosInteractor.Companion.CARD_DEMO
import gr.grnet.eudiwallet.demos.interactor.DemoPartialState
import gr.grnet.eudiwallet.demos.model.DemoTarget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DemoViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor = FakeDemosInteractor()
    private val store = ViewModelStore()
    private lateinit var viewModel: DemoViewModel

    @Before
    fun before() {
        viewModel = DemoViewModel(interactor)
        store.put("demo", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    private fun load() {
        viewModel.handleEvents(Event.Load("card"))
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `each load shows the wallet as it is then`() {
        load()
        assertEquals(State(demo = CARD_DEMO), viewModel.viewState.value)

        val ready = CARD_DEMO.copy(preparations = CARD_DEMO.preparations.take(1))
        interactor.demo = DemoPartialState.Success(ready)
        load()

        assertEquals(State(demo = ready), viewModel.viewState.value)
    }

    @Test
    fun `an error stays until a load succeeds`() {
        interactor.demo = DemoPartialState.Failure("broken")
        load()
        assertEquals(State(error = "broken"), viewModel.viewState.value)

        interactor.demo = DemoPartialState.Success(CARD_DEMO)
        load()

        assertEquals(State(demo = CARD_DEMO), viewModel.viewState.value)
    }

    @Test
    fun `a page that did not open is an error, and trying again shows the demo`() {
        load()

        viewModel.handleEvents(Event.PageNotOpened("https://example.org"))
        assertEquals(
            State(demo = CARD_DEMO, error = "Cannot open https://example.org"),
            viewModel.viewState.value,
        )

        load()
        assertEquals(State(demo = CARD_DEMO), viewModel.viewState.value)
    }

    @Test
    fun `a button opens its screen or its page, and back leaves the demo`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.ButtonPressed(DemoTarget.Screen("ADD")))
            assertEquals(Effect.Navigation.SwitchScreen("ADD"), awaitItem())

            viewModel.handleEvents(Event.ButtonPressed(DemoTarget.Page("https://example.org")))
            assertEquals(Effect.OpenPage("https://example.org"), awaitItem())

            viewModel.handleEvents(Event.Pop)
            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }

    @Test
    fun `a demo this build does not have closes the screen`() = coroutineRule.runTest {
        interactor.demo = DemoPartialState.NotFound

        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.Load("other"))

            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }
}
