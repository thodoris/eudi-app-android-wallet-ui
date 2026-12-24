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

package gr.grnet.eudiwallet.setup.ui.about

import androidx.lifecycle.ViewModelStore
import eu.europa.ec.commonfeature.config.TrustMarkMode
import eu.europa.ec.commonfeature.config.TrustMarkUiConfig
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import eu.europa.ec.uilogic.serializer.UiSerializer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

@OptIn(ExperimentalCoroutinesApi::class)
class AboutViewModelTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val settings = mock<SettingsInteractor> {
        on { getChangelogUrl() } doReturn CHANGELOG
    }
    private val serializer = mock<UiSerializer> {
        on { toBase64(TrustMarkUiConfig(TrustMarkMode.About), TrustMarkUiConfig.Parser) } doReturn "about"
    }
    private val store = ViewModelStore()

    private fun viewModel() = AboutViewModel(settings, serializer).also { store.put("about", it) }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `the trust mark opens upstream's page as upstream's menu does`() = coroutineRule.runTest {
        val viewModel = viewModel()

        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.TrustMarkSelected)

            assertEquals(Effect.Navigation.SwitchScreen("TRUST_MARK?trustMarkConfig=about"), awaitItem())
        }
    }

    @Test
    fun `the changelog opens upstream's address`() = coroutineRule.runTest {
        val viewModel = viewModel()

        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.ChangelogSelected)

            assertEquals(Effect.OpenPage(CHANGELOG), awaitItem())
        }
    }

    @Test
    fun `a page that no app opens is named, until the next try`() = coroutineRule.runTest {
        val viewModel = viewModel()

        viewModel.handleEvents(Event.PageNotOpened(CHANGELOG))
        assertEquals(CHANGELOG, viewModel.viewState.value.couldNotOpen)

        viewModel.handleEvents(Event.ChangelogSelected)
        assertNull(viewModel.viewState.value.couldNotOpen)
    }

    @Test
    fun `back pops the screen`() = coroutineRule.runTest {
        val viewModel = viewModel()

        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.Pop)

            assertEquals(Effect.Navigation.Pop, awaitItem())
        }
    }

    private companion object {
        const val CHANGELOG = "https://changelog.example"
    }
}
