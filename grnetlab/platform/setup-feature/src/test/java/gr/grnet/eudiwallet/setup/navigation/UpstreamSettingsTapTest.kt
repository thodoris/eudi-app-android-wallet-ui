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

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.dashboardfeature.ui.settings.SettingsScreen
import eu.europa.ec.dashboardfeature.ui.settings.SettingsViewModel
import eu.europa.ec.dashboardfeature.ui.settings.model.SettingsItemUi
import eu.europa.ec.dashboardfeature.ui.settings.model.SettingsMenuItemType
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.uilogic.component.AppIcons
import gr.grnet.eudiwallet.setup.ui.component.menuRowData
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Hook H5's line in upstream's Settings screen: a tap on a row of ours opens the row's route. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w400dp-h800dp")
class UpstreamSettingsTapTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val row = SettingsItemUi(
        type = SettingsMenuItemType.VARIANT,
        data = menuRowData(id = "row", title = "Our row", note = null, icon = AppIcons.Settings),
        route = "OUR_ROUTE",
    )
    private val interactor = mock<SettingsInteractor> {
        on { getAppVersion() } doReturn "test"
        on { getSettingsItemsUi(anyOrNull()) } doReturn listOf(row)
    }
    private val resources = mock<ResourceProvider> {
        on { getString(any()) } doReturn "text"
    }
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    @After
    fun after() = store.clear()

    @Test
    fun `a tap on a row of ours opens its screen`() {
        val viewModel = SettingsViewModel(interactor, resources, mock()).also { store.put("settings", it) }
        composeRule.setContent { SettingsScreen(navController, viewModel) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Our row").performClick()
        composeRule.waitForIdle()

        verify(navController).navigate(eq("OUR_ROUTE"), any<NavOptionsBuilder.() -> Unit>())
    }
}
