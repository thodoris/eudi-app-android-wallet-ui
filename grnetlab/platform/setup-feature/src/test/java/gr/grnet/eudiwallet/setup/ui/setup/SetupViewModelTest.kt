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

package gr.grnet.eudiwallet.setup.ui.setup

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import gr.grnet.eudiwallet.setup.interactor.SetupInteractor
import gr.grnet.eudiwallet.setup.ui.setup.model.ProfileUi
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class SetupViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val profiles = listOf(
        ProfileUi(id = "first", name = "First", isActive = true),
        ProfileUi(id = "second", name = "Second", isActive = false),
    )

    private val interactor = object : SetupInteractor {
        override fun getProfiles(): List<ProfileUi> = profiles
    }

    private val store = ViewModelStore()
    private lateinit var viewModel: SetupViewModel

    @Before
    fun before() {
        viewModel = SetupViewModel(interactor)
        store.put("setup", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `Init lists the interactor's profiles`() {
        viewModel.handleEvents(Event.Init)

        assertEquals(profiles, viewModel.viewState.value.profiles)
    }

    @Test
    fun `back pops the screen`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.Pop)

            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }
}
