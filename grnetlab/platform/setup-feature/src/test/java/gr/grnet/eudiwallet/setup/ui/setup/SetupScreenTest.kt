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
import gr.grnet.eudiwallet.setup.interactor.AboutWalletPartialState
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchPartialState
import gr.grnet.eudiwallet.setup.ui.setup.FakeSetupInteractor.Companion.TOOL
import gr.grnet.eudiwallet.setup.ui.setup.FakeSetupInteractor.Companion.card
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w400dp-h800dp")
class SetupScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val interactor = FakeSetupInteractor()
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    @After
    fun after() = store.clear()

    private fun showScreen() {
        val viewModel = SetupViewModel(interactor).also { store.put("setup", it) }
        composeRule.setContent { SetupScreen(navController, viewModel) }
    }

    /** While the card cannot be read, the screen shows the error instead; closing it leaves the screen. */
    @Test
    fun `closing the error leaves the screen`() {
        interactor.about = AboutWalletPartialState.Failure("broken")
        showScreen()
        composeRule.onNodeWithText("broken", substring = true).assertIsDisplayed()

        composeRule.onNodeWithContentDescription(context.getString(AppIcons.Close.contentDescriptionId)).performClick()
        composeRule.waitForIdle()

        verify(navController).popBackStack()
    }

    /** On a phone that declares StrongBox, the card explains the check's result and offers "Check again". */
    @Test
    fun `with StrongBox the card has the note and Check again`() {
        interactor.about = AboutWalletPartialState.Success(card(canCheckKeysAgain = true))
        showScreen()
        composeRule.onNodeWithText("https://issuer.example").assertExists()

        composeRule.onNodeWithText(context.getString(R.string.grnetlab_setup_keys_note)).assertExists()
        composeRule.onNodeWithText(context.getString(R.string.grnetlab_setup_keys_check_again)).assertExists()
    }

    /** Without StrongBox no check runs, so there is no result to explain or repeat. */
    @Test
    fun `without StrongBox the card has neither the note nor Check again`() {
        interactor.about = AboutWalletPartialState.Success(card(canCheckKeysAgain = false))
        showScreen()
        composeRule.onNodeWithText("https://issuer.example").assertExists()

        composeRule.onNodeWithText(context.getString(R.string.grnetlab_setup_keys_note)).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.grnetlab_setup_keys_check_again)).assertDoesNotExist()
    }

    /** The active profile's row carries the "Active" label and cannot be selected. */
    @Test
    fun `the active profile cannot be selected`() {
        showScreen()

        composeRule.onNodeWithText(context.getString(R.string.grnetlab_setup_profile_active)).assertIsNotEnabled()
    }

    @Test
    fun `tapping a tool opens its screen`() {
        showScreen()

        composeRule.onNodeWithText(context.getString(TOOL.text)).performClick()
        composeRule.waitForIdle()

        verify(navController).navigate("TOOL_ROUTE")
    }

    @Test
    fun `a build without tools has no tools section`() {
        interactor.toolList = emptyList()
        showScreen()
        composeRule.onNodeWithText("https://issuer.example").assertExists()

        composeRule.onNodeWithText(context.getString(R.string.grnetlab_setup_tools)).assertDoesNotExist()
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

    /** Unlike the card's error, which only leaves the screen. */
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
