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

package gr.grnet.eudiwallet.knowndata.ui.parties

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.knowndata.FakeKnownDataInteractor
import gr.grnet.eudiwallet.knowndata.FakeKnownDataInteractor.Companion.SHOP_ROW
import gr.grnet.eudiwallet.knowndata.interactor.KnownPartiesPartialState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KnownPartiesViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor = FakeKnownDataInteractor()
    private val store = ViewModelStore()
    private lateinit var viewModel: KnownPartiesViewModel

    @Before
    fun before() {
        viewModel = KnownPartiesViewModel(interactor)
        store.put("parties", viewModel)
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
    fun `each load reads the history again`() {
        load()
        assertEquals(listOf(SHOP_ROW), viewModel.viewState.value.parties)

        interactor.parties = KnownPartiesPartialState.Success(emptyList())
        load()

        assertEquals(emptyList<Any>(), viewModel.viewState.value.parties)
        assertEquals(2, interactor.reads)
    }

    @Test
    fun `a history that cannot be read shows the error until a load succeeds`() {
        interactor.parties = KnownPartiesPartialState.Failure("broken")
        load()
        assertEquals("broken", viewModel.viewState.value.error)

        interactor.parties = KnownPartiesPartialState.Success(listOf(SHOP_ROW))
        load()

        assertNull(viewModel.viewState.value.error)
    }

    @Test
    fun `selecting a party opens its screen with its newest sharing`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.PartySelected(SHOP_ROW))

            assertEquals(Effect.Navigation.SwitchScreen("GRNETLAB_KNOWN_DATA_PARTY?sharingId=two"), awaitItem())
        }
    }

    @Test
    fun `back pops the screen`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.Pop)

            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }
}
