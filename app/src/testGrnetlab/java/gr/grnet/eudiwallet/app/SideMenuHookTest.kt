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
import eu.europa.ec.dashboardfeature.interactor.DashboardInteractor
import eu.europa.ec.dashboardfeature.ui.dashboard.DashboardViewModel
import eu.europa.ec.dashboardfeature.ui.dashboard.Effect
import eu.europa.ec.dashboardfeature.ui.dashboard.Event
import eu.europa.ec.dashboardfeature.ui.dashboard.model.SideMenuTypeUi
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.testlogic.extension.runFlowTest
import eu.europa.ec.testlogic.extension.runTest
import eu.europa.ec.testlogic.rule.CoroutineTestRule
import eu.europa.ec.uilogic.serializer.UiSerializer
import kotlinx.coroutines.test.runCurrent
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
 * Hook H6 in upstream's side menu, as [SettingsHookTest] is for hook H5 in its Settings. That a tap sends
 * the route is one line in upstream's SideMenuScreen, which is internal: the guard and the port keep it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SideMenuHookTest {

    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor: DashboardInteractor = mock()
    private val resources: ResourceProvider = mock()
    private val store = ViewModelStore()
    private lateinit var viewModel: DashboardViewModel

    @Before
    fun before() {
        whenever(resources.getString(any())).thenReturn("Menu")
        whenever(interactor.getSideMenuOptions()).thenReturn(emptyList())
        viewModel = DashboardViewModel(
            dashboardInteractor = interactor,
            uiSerializer = mock<UiSerializer>(),
            resourceProvider = resources,
        )
        store.put("dashboard", viewModel)
        viewModel.handleEvents(Event.SideMenu.Open)
    }

    @After
    fun after() {
        store.clear()
        coroutineRule.testScope.runCurrent()
    }

    @Test
    fun `an item's route closes the menu and opens its screen`() = coroutineRule.runTest {
        assertTrue(viewModel.viewState.value.isSideMenuVisible)

        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.SideMenu.RouteSelected(ROUTE))

            assertEquals(Effect.Navigation.SwitchScreen(screenRoute = ROUTE), awaitItem())
        }
        assertFalse(viewModel.viewState.value.isSideMenuVisible)
    }

    /** The kind alone, without a route, leads nowhere. */
    @Test
    fun `a tap on our kind of item alone does nothing`() = coroutineRule.runTest {
        viewModel.effect.runFlowTest {
            viewModel.handleEvents(Event.SideMenu.ItemClicked(SideMenuTypeUi.VARIANT))
            coroutineRule.testScope.runCurrent()

            expectNoEvents()
        }
        assertTrue(viewModel.viewState.value.isSideMenuVisible)
    }

    private companion object {
        const val ROUTE = "GRNETLAB_PROFILES"
    }
}
