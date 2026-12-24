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

package gr.grnet.eudiwallet.setup.ui.profiles

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavController
import androidx.test.core.app.ApplicationProvider
import eu.europa.ec.uilogic.component.AppIcons
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchPartialState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w400dp-h800dp")
class ProfilesScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val interactor = FakeProfilesInteractor()
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    @After
    fun after() = store.clear()

    private fun showScreen() {
        val viewModel = ProfilesViewModel(interactor).also { store.put("profiles", it) }
        composeRule.setContent { ProfilesScreen(navController, viewModel) }
    }

    /** The active profile's row carries the "Active" label and cannot be selected. */
    @Test
    fun `the active profile cannot be selected`() {
        showScreen()

        composeRule.onNodeWithText(context.getString(R.string.grnetlab_setup_profile_active)).assertIsNotEnabled()
    }

    /** No sheet and no PIN: nothing is deleted, and the app starts again locked. */
    @Test
    fun `tapping another profile switches to it`() {
        showScreen()

        composeRule.onNodeWithText("Second").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("switchTo second"), interactor.switch.calls)
        verifyNoInteractions(navController)
    }

    @Test
    fun `closing the error of a switch that failed ends the app`() {
        interactor.switch.result = ProfileSwitchPartialState.Failure("disk full")
        showScreen()
        composeRule.onNodeWithText("Second").performClick()
        composeRule.onNodeWithText("disk full", substring = true).assertIsDisplayed()

        composeRule.onNodeWithContentDescription(context.getString(AppIcons.Close.contentDescriptionId)).performClick()
        composeRule.waitForIdle()

        assertEquals("endProcess", interactor.switch.calls.last())
        verifyNoInteractions(navController)
    }
}
