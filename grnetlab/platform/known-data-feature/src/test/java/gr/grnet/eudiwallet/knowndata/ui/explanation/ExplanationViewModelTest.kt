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

package gr.grnet.eudiwallet.knowndata.ui.explanation

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.knowndata.FakeExplanationInteractor
import gr.grnet.eudiwallet.knowndata.FakeExplanationInteractor.Companion.SHOP_EXPLANATION
import gr.grnet.eudiwallet.knowndata.interactor.ExplanationPartialState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExplanationViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor = FakeExplanationInteractor()
    private val store = ViewModelStore()
    private lateinit var viewModel: ExplanationViewModel

    @Before
    fun before() {
        viewModel = ExplanationViewModel(interactor)
        store.put("explanation", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    private fun load(requestId: String?) {
        viewModel.handleEvents(Event.Load(requestId))
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `the request asked for is shown, and read again each time`() {
        load("two")
        load(null)

        assertEquals(State(isLoading = false, explanation = SHOP_EXPLANATION), viewModel.viewState.value)
        assertEquals(listOf("two", null), interactor.asked)
    }

    /** Upstream's details can delete it. */
    @Test
    fun `a request that is gone closes its screen`() = coroutineRule.runTest {
        interactor.explanation = ExplanationPartialState.NotFound
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.Load("two"))

            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }

    @Test
    fun `without any request the newest's screen stays, and says so`() = coroutineRule.runTest {
        load(null)
        interactor.explanation = ExplanationPartialState.NotFound
        viewModel.effect.runFlowTest {
            load(null)

            assertEquals(State(isLoading = false), viewModel.viewState.value)
            expectNoEvents()
        }
    }

    @Test
    fun `a history that cannot be read shows the error until a load succeeds`() {
        interactor.explanation = ExplanationPartialState.Failure("broken")
        load(null)
        assertEquals(State(isLoading = false, error = "broken"), viewModel.viewState.value)

        interactor.explanation = ExplanationPartialState.Success(SHOP_EXPLANATION)
        load(null)

        assertNull(viewModel.viewState.value.error)
        assertEquals(SHOP_EXPLANATION, viewModel.viewState.value.explanation)
    }

    @Test
    fun `the details are upstream's, and the others are the list`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.DetailsSelected("two"))
            assertEquals(Effect.Navigation.SwitchScreen("TRANSACTION_DETAILS?transactionId=two"), awaitItem())

            viewModel.handleEvents(Event.OthersSelected)
            assertEquals(Effect.Navigation.SwitchScreen("GRNETLAB_REQUESTS"), awaitItem())
        }
    }
}
