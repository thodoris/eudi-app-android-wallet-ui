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

package gr.grnet.eudiwallet.app

import android.app.Application
import androidx.lifecycle.ViewModelStore
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.dashboardfeature.ui.settings.Effect
import eu.europa.ec.dashboardfeature.ui.settings.Event
import eu.europa.ec.dashboardfeature.ui.settings.SettingsViewModel
import eu.europa.ec.dashboardfeature.ui.settings.model.SettingsMenuItemType
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import eu.europa.ec.uilogic.serializer.UiSerializer
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Hook H5 in upstream's Settings: a row with a route opens it. A lost line of the hook in the view
 * model or the model does not compile; a wrong one fails here. UpstreamSettingsTapTest in the setup
 * module checks that a tap sends the route. As in the composition test, a plain Application replaces
 * the wallet's, which would start Koin and the Android Keystore.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SettingsHookTest {

    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor: SettingsInteractor = mock()
    private val resources: ResourceProvider = mock()
    private val store = ViewModelStore()
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun before() {
        whenever(resources.getString(any())).thenReturn("Settings")
        whenever(interactor.getAppVersion()).thenReturn("test")
        viewModel = SettingsViewModel(
            settingsInteractor = interactor,
            resourceProvider = resources,
            uiSerializer = mock<UiSerializer>(),
        )
        store.put("settings", viewModel)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `a row's route opens its screen`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.RouteSelected(ROUTE))

            assertEquals(Effect.Navigation.SwitchScreen(screenRoute = ROUTE), awaitItem())
        }
    }

    /** The kind alone, without a route, leads nowhere. */
    @Test
    fun `a tap on our kind of row alone does nothing`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.ItemClicked(SettingsMenuItemType.VARIANT, mock()))
            coroutineRule.testScope.runCurrent()

            expectNoEvents()
        }
    }

    private companion object {
        const val ROUTE = "GRNETLAB_ADVANCED"
    }
}
