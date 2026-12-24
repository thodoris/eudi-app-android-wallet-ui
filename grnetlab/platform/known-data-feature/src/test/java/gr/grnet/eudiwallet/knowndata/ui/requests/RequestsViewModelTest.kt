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

package gr.grnet.eudiwallet.knowndata.ui.requests

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.knowndata.FakeExplanationInteractor
import gr.grnet.eudiwallet.knowndata.FakeExplanationInteractor.Companion.SHOP_REQUEST
import gr.grnet.eudiwallet.knowndata.interactor.RequestsPartialState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RequestsViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor = FakeExplanationInteractor()
    private val store = ViewModelStore()
    private lateinit var viewModel: RequestsViewModel

    @Before
    fun before() {
        viewModel = RequestsViewModel(interactor)
        store.put("requests", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    private fun load() {
        viewModel.handleEvents(Event.Load)
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `a history that cannot be read shows the error until a load succeeds`() {
        val success = interactor.requests
        interactor.requests = RequestsPartialState.Failure("broken")
        load()
        assertEquals(State(error = "broken"), viewModel.viewState.value)

        interactor.requests = success
        load()

        assertEquals(State(requests = listOf(SHOP_REQUEST)), viewModel.viewState.value)
    }

    @Test
    fun `a request opens its explanation, and back leaves the list`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.RequestSelected(SHOP_REQUEST))
            assertEquals(Effect.Navigation.SwitchScreen("GRNETLAB_EXPLANATION?requestId=two"), awaitItem())

            viewModel.handleEvents(Event.Pop)
            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }
}
