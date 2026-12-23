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

package gr.grnet.eudiwallet.setup.ui.blocked

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavController
import androidx.test.core.app.ApplicationProvider
import eu.europa.ec.uilogic.component.AppIcons
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.interactor.SwitchRoutePartialState
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w400dp-h800dp")
class ProfileBlockedScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val interactor = FakeProfileBlockedInteractor()
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    @After
    fun after() = store.clear()

    /** The switch is the only way out inside the app, so its failure must not end the screen. */
    @Test
    fun `closing the error of a switch that could not start keeps the screen`() {
        interactor.switchFailure = SwitchRoutePartialState.Failure("no PIN store")
        val viewModel = ProfileBlockedViewModel(interactor).also { store.put("blocked", it) }
        composeRule.setContent { ProfileBlockedScreen(navController, viewModel) }

        composeRule.onNodeWithText("Upstream dev").performScrollTo().performClick()
        composeRule.onNodeWithText(context.getString(R.string.grnetlab_switch_sheet_confirm)).performClick()
        composeRule.onNodeWithText("no PIN store", substring = true).assertIsDisplayed()

        composeRule.onNodeWithContentDescription(context.getString(AppIcons.Close.contentDescriptionId)).performClick()

        composeRule.onNodeWithText("no PIN store", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.grnetlab_profile_blocked_title)).assertExists()
        verifyNoInteractions(navController)
    }
}
