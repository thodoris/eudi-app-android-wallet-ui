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

package gr.grnet.eudiwallet.setup.navigation

import android.app.Application
import androidx.lifecycle.ViewModelStore
import eu.europa.ec.dashboardfeature.interactor.DashboardInteractor
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.dashboardfeature.ui.dashboard.DashboardViewModel
import eu.europa.ec.dashboardfeature.ui.dashboard.model.SideMenuTypeUi
import eu.europa.ec.dashboardfeature.ui.settings.SettingsViewModel
import eu.europa.ec.dashboardfeature.ui.settings.model.SettingsMenuItemType
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import eu.europa.ec.uilogic.serializer.UiSerializerImpl
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import eu.europa.ec.dashboardfeature.ui.dashboard.Effect as MenuEffect
import eu.europa.ec.dashboardfeature.ui.dashboard.Event as MenuEvent
import eu.europa.ec.dashboardfeature.ui.settings.Effect as SettingsEffect
import eu.europa.ec.dashboardfeature.ui.settings.Event as SettingsEvent

/**
 * Our menus open two of upstream's screens and make three of its changes themselves. These tests ask
 * upstream's own view models what a tap does, so an update that changes it (a PIN check before a
 * switch, say) fails here, where the merge alone would hide it (grnetlab/docs/adr/0017-*).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class UpstreamTapsTest {
    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val serializer = UiSerializerImpl()
    private val resources = mock<ResourceProvider> {
        on { getString(any()) } doReturn "text"
    }
    private val settings = mock<SettingsInteractor> {
        on { getAppVersion() } doReturn "test"
        on { getSettingsItemsUi(anyOrNull()) } doReturn emptyList()
    }
    private val store = ViewModelStore()

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    private fun assertMenuOpens(route: String, item: SideMenuTypeUi) = coroutineRule.runTest {
        val menu = mock<DashboardInteractor> { on { getSideMenuOptions() } doReturn emptyList() }
        val viewModel = DashboardViewModel(
            dashboardInteractor = menu,
            uiSerializer = serializer,
            resourceProvider = resources,
        )
        store.put("dashboard", viewModel)

        viewModel.effect.runFlowTest {
            viewModel.handleEvents(MenuEvent.SideMenu.ItemClicked(item))

            assertEquals(MenuEffect.Navigation.SwitchScreen(screenRoute = route), awaitItem())
        }
    }

    /** The change itself, and no screen before it, as our page Advanced does. */
    private fun assertChangesAtOnce(item: SettingsMenuItemType, change: suspend SettingsInteractor.() -> Unit) =
        coroutineRule.runTest {
            val viewModel = SettingsViewModel(
                settingsInteractor = settings,
                resourceProvider = resources,
                uiSerializer = serializer,
            )
            store.put("settings", viewModel)
            val effects = mutableListOf<SettingsEffect>()
            val collecting = launch { viewModel.effect.toList(effects) }

            viewModel.handleEvents(SettingsEvent.ItemClicked(item, mock()))
            coroutineRule.testScope.runCurrent()
            collecting.cancel()

            verify(settings).change()
            assertEquals(emptyList<SettingsEffect>(), effects.filterIsInstance<SettingsEffect.Navigation>())
        }

    @Test
    fun `Change PIN opens as upstream's menu opens it`() =
        assertMenuOpens(route = changePinRoute(), item = SideMenuTypeUi.CHANGE_PIN)

    @Test
    fun `the Trust Mark opens as upstream's menu opens it`() =
        assertMenuOpens(route = trustMarkRoute(serializer), item = SideMenuTypeUi.ABOUT)

    @Test
    fun `the registration check changes at a tap`() =
        assertChangesAtOnce(SettingsMenuItemType.REGISTRATION_CHECK) { toggleRegistrationCheck() }

    @Test
    fun `requests from apps and websites change at a tap`() =
        assertChangesAtOnce(SettingsMenuItemType.DC_API) { toggleDCAPI() }

    @Test
    fun `the batch counter changes at a tap`() =
        assertChangesAtOnce(SettingsMenuItemType.SHOW_BATCH_ISSUANCE_COUNTER) { toggleShowBatchIssuanceCounter() }
}
