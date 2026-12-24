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

package gr.grnet.eudiwallet.setup.ui.language

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.setup.interactor.LanguagePartialState
import gr.grnet.eudiwallet.setup.ui.language.FakeLanguageInteractor.Companion.GREEK
import gr.grnet.eudiwallet.setup.ui.language.FakeLanguageInteractor.Companion.PHONES
import gr.grnet.eudiwallet.setup.ui.language.model.LanguageUi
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
class LanguageViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor = FakeLanguageInteractor()
    private val store = ViewModelStore()
    private lateinit var viewModel: LanguageViewModel

    @Before
    fun before() {
        viewModel = LanguageViewModel(interactor)
        store.put("language", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `selecting another language changes to it, once, and the screen waits for the restart`() {
        repeat(2) { viewModel.handleEvents(Event.LanguageSelected(GREEK)) }
        coroutineRule.testScope.runCurrent()

        assertEquals(listOf(GREEK), interactor.changes)
        assertTrue(viewModel.viewState.value.isChanging)
    }

    @Test
    fun `selecting the active language does nothing`() {
        viewModel.handleEvents(Event.LanguageSelected(PHONES))
        coroutineRule.testScope.runCurrent()

        assertEquals(emptyList<LanguageUi>(), interactor.changes)
        assertFalse(viewModel.viewState.value.isChanging)
    }

    @Test
    fun `back does nothing while the language changes`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.LanguageSelected(GREEK))
            viewModel.handleEvents(Event.Pop)
            coroutineRule.testScope.runCurrent()

            expectNoEvents()
        }
    }

    @Test
    fun `back pops the screen`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.Pop)

            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }

    @Test
    fun `a change that fails shows its error, and after it another try is possible`() {
        interactor.result = LanguagePartialState.Failure("not allowed")
        viewModel.handleEvents(Event.LanguageSelected(GREEK))
        coroutineRule.testScope.runCurrent()
        assertFalse(viewModel.viewState.value.isChanging)
        assertEquals("not allowed", viewModel.viewState.value.error)

        viewModel.handleEvents(Event.ErrorClosed)
        assertNull(viewModel.viewState.value.error)
        viewModel.handleEvents(Event.LanguageSelected(GREEK))
        coroutineRule.testScope.runCurrent()

        assertEquals(listOf(GREEK, GREEK), interactor.changes)
    }

    @Test
    fun `a language changed in Android's settings shows when the screen shows again`() {
        interactor.listed = listOf(PHONES.copy(isActive = false), GREEK.copy(isActive = true))

        viewModel.handleEvents(Event.Shown)

        assertEquals(interactor.listed, viewModel.viewState.value.languages)
    }
}
