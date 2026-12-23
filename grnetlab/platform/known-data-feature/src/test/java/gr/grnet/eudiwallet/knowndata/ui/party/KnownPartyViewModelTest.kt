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

package gr.grnet.eudiwallet.knowndata.ui.party

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.knowndata.FakeKnownDataInteractor
import gr.grnet.eudiwallet.knowndata.FakeKnownDataInteractor.Companion.SHOP
import gr.grnet.eudiwallet.knowndata.interactor.KnownPartyPartialState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KnownPartyViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor = FakeKnownDataInteractor()
    private val store = ViewModelStore()
    private lateinit var viewModel: KnownPartyViewModel

    @Before
    fun before() {
        viewModel = KnownPartyViewModel(interactor)
        store.put("party", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    private fun load() {
        viewModel.handleEvents(Event.Load("two"))
        coroutineRule.testScope.runCurrent()
    }

    /** Upstream's details can delete the sharing the screen was opened with. */
    @Test
    fun `shown again, the party is found by any of its sharings`() {
        load()
        assertEquals(SHOP, viewModel.viewState.value.party)

        load()

        assertEquals(listOf(setOf("two"), setOf("two", "one")), interactor.asked)
    }

    @Test
    fun `a party with no sharing left closes the screen`() = coroutineRule.runTest {
        interactor.party = KnownPartyPartialState.Gone
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.Load("two"))

            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }

    @Test
    fun `a history that cannot be read shows the error until a load succeeds`() {
        interactor.party = KnownPartyPartialState.Failure("broken")
        load()
        assertEquals("broken", viewModel.viewState.value.error)

        interactor.party = KnownPartyPartialState.Success(SHOP)
        load()

        assertNull(viewModel.viewState.value.error)
    }

    @Test
    fun `selecting a sharing opens upstream's details of it`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.SharingSelected(SHOP.sharings.last()))

            assertEquals(Effect.Navigation.SwitchScreen("TRANSACTION_DETAILS?transactionId=one"), awaitItem())
        }
    }
}
