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

package gr.grnet.eudiwallet.setup.ui.notifications

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.notices.adapter.NoticesState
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
class NotificationsViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor = FakeNotificationsInteractor(NoticesState.NOT_ALLOWED)
    private val store = ViewModelStore()
    private lateinit var viewModel: NotificationsViewModel

    @Before
    fun before() {
        viewModel = NotificationsViewModel(interactor)
        store.put("notifications", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    private suspend fun effectOf(event: Event): Effect {
        var effect: Effect? = null
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(event)
            effect = awaitItem()
        }
        return checkNotNull(effect)
    }

    @Test
    fun `each time the page shows, it reads the phone again`() = coroutineRule.runTest {
        viewModel.handleEvents(Event.Shown)
        assertEquals(NoticesState.NOT_ALLOWED, viewModel.viewState.value.notices)

        interactor.current = NoticesState.ON
        viewModel.handleEvents(Event.Shown)

        assertEquals(NoticesState.ON, viewModel.viewState.value.notices)
    }

    @Test
    fun `where Android can ask, the button asks it`() = coroutineRule.runTest {
        viewModel.handleEvents(Event.Shown)

        assertEquals(Effect.AskAndroid, effectOf(Event.ButtonTapped))
    }

    @Test
    fun `on, or off where only the phone's settings help, the button opens them`() = coroutineRule.runTest {
        listOf(NoticesState.ON, NoticesState.OFF_IN_SETTINGS).forEach { state ->
            interactor.current = state
            viewModel.handleEvents(Event.Shown)

            assertEquals(Effect.OpenPhoneSettings, effectOf(Event.ButtonTapped))
        }
    }

    @Test
    fun `allowed in Android's question, the page says so`() = coroutineRule.runTest {
        viewModel.handleEvents(Event.Shown)
        interactor.current = NoticesState.ON

        viewModel.handleEvents(Event.Answered(isAllowed = true, wasRefusedOnce = false, isRefusedOnce = false))

        assertEquals(NoticesState.ON, viewModel.viewState.value.notices)
    }

    /** Android shows its question once more after a first refusal, and not after a second. */
    @Test
    fun `after a refusal it can ask again until Android answers without asking`() = coroutineRule.runTest {
        viewModel.handleEvents(Event.Shown)

        viewModel.handleEvents(Event.Answered(isAllowed = false, wasRefusedOnce = false, isRefusedOnce = true))
        assertTrue("after the first refusal", viewModel.viewState.value.canAsk)

        viewModel.handleEvents(Event.Answered(isAllowed = false, wasRefusedOnce = true, isRefusedOnce = false))
        assertTrue("after the second, which the user did see", viewModel.viewState.value.canAsk)

        viewModel.handleEvents(Event.Answered(isAllowed = false, wasRefusedOnce = false, isRefusedOnce = false))
        assertFalse("after an answer without a question", viewModel.viewState.value.canAsk)
        assertEquals(Effect.OpenPhoneSettings, effectOf(Event.ButtonTapped))
    }

    @Test
    fun `back pops the screen`() = coroutineRule.runTest {
        assertEquals(Effect.Navigation.Pop, effectOf(Event.Pop))
    }
}
