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
import android.content.Context
import androidx.lifecycle.ViewModelStore
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractorImpl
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
import org.junit.Assert.assertNull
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
 * Hook H5 in upstream's Settings: the entry VARIANT_SETUP opens the route the interactor gives,
 * and does nothing without one; upstream's own interactor gives none. A lost line of the hook does
 * not compile (the enum value, the default method, the exhaustive `when`); a wrong one fails here.
 * As in the composition test, a plain Application replaces the wallet's, which would start Koin
 * and the Android Keystore.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SettingsHookTest {

    @get:Rule
    val coroutineRule = CoroutineTestRule()

    private val interactor: SettingsInteractor = mock()
    private val resources: ResourceProvider = mock()
    private val context: Context = mock()
    private val store = ViewModelStore()
    private lateinit var viewModel: SettingsViewModel

    private val click get() = Event.ItemClicked(SettingsMenuItemType.VARIANT_SETUP, context)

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
    fun `the entry opens the route the interactor gives`() = coroutineRule.runTest {
        whenever(interactor.getVariantSetupRoute()).thenReturn(ROUTE)

        viewModel.effect.runFlowTest {
            viewModel.handleEvents(click)

            assertEquals(Effect.Navigation.SwitchScreen(screenRoute = ROUTE), awaitItem())
        }
    }

    @Test
    fun `without a route the entry does nothing`() = coroutineRule.runTest {
        whenever(interactor.getVariantSetupRoute()).thenReturn(null)

        viewModel.effect.runFlowTest {
            viewModel.handleEvents(click)
            coroutineRule.testScope.runCurrent()

            expectNoEvents()
        }
    }

    @Test
    fun `upstream's interactor gives no route`() {
        val upstream = SettingsInteractorImpl(
            biometricInteractor = mock(),
            configLogic = mock(),
            logController = mock(),
            resourceProvider = mock(),
            prefKeys = mock(),
            dcapiSettingProvider = mock(),
            walletCoreDCAPIRegistrationController = mock(),
        )

        assertNull(upstream.getVariantSetupRoute())
    }

    private companion object {
        const val ROUTE = "GRNETLAB_SETUP"
    }
}
