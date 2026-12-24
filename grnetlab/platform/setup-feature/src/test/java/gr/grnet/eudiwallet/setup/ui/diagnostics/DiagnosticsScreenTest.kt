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

package gr.grnet.eudiwallet.setup.ui.diagnostics

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavController
import androidx.test.core.app.ApplicationProvider
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.interactor.AboutWalletPartialState
import gr.grnet.eudiwallet.setup.ui.diagnostics.FakeDiagnosticsInteractor.Companion.card
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import eu.europa.ec.resourceslogic.R as UpstreamR

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w400dp-h800dp")
class DiagnosticsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val application: Application = ApplicationProvider.getApplicationContext()
    private val interactor = FakeDiagnosticsInteractor()
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    private val logTitle get() = composeRule.onNodeWithText(application.getString(R.string.grnetlab_setup_log))
    private val logRow get() =
        composeRule.onNodeWithText(application.getString(UpstreamR.string.settings_screen_option_retrieve_logs))
    private val logNote get() = composeRule.onNodeWithText(application.getString(R.string.grnetlab_setup_log_note))

    @After
    fun after() = store.clear()

    private fun showScreen() {
        val viewModel = DiagnosticsViewModel(interactor).also { store.put("diagnostics", it) }
        composeRule.setContent { DiagnosticsScreen(navController, viewModel) }
    }

    /** The log is what explains a card that cannot be read, so the error must not hide it. */
    @Test
    fun `while the card cannot be read the log stays in reach, and Try again reads the card`() {
        interactor.about = AboutWalletPartialState.Failure("broken")
        showScreen()
        composeRule.onNodeWithText("broken").assertIsDisplayed()
        logTitle.assertIsDisplayed()
        logRow.assertIsDisplayed()

        interactor.about = AboutWalletPartialState.Success(card())
        composeRule.onNodeWithText(application.getString(R.string.grnetlab_setup_try_again))
            .performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("broken").assertDoesNotExist()
        composeRule.onNodeWithText("https://issuer.example").assertExists()
    }

    /** The log is one for all profiles and holds documents' data, which its name does not tell. */
    @Test
    fun `the log says what it holds before it is shared`() {
        showScreen()

        logRow.assertIsDisplayed()
        logNote.assertIsDisplayed()
    }

    @Test
    fun `tapping the log offers its files to other apps`() {
        val file = Uri.parse("content://log/0")
        interactor.logFiles = listOf(file)
        showScreen()

        logRow.performClick()
        composeRule.waitForIdle()

        val chooser = shadowOf(application).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val share = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        assertEquals(Intent.ACTION_SEND_MULTIPLE, share?.action)
        assertEquals(listOf(file), share?.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java))
    }

    @Test
    fun `a build that keeps no log does not offer it`() {
        interactor.keepsLog = false
        showScreen()
        composeRule.onNodeWithText("https://issuer.example").assertExists()

        logTitle.assertDoesNotExist()
        logRow.assertDoesNotExist()
        logNote.assertDoesNotExist()
    }

    /** On a phone that declares StrongBox, the card explains the check's result and offers "Check again". */
    @Test
    fun `with StrongBox the card has the note and Check again`() {
        interactor.about = AboutWalletPartialState.Success(card(canCheckKeysAgain = true))
        showScreen()
        composeRule.onNodeWithText("https://issuer.example").assertExists()

        composeRule.onNodeWithText(application.getString(R.string.grnetlab_setup_keys_note)).assertExists()
        composeRule.onNodeWithText(application.getString(R.string.grnetlab_setup_keys_check_again)).assertExists()
    }

    /** Without StrongBox no check runs, so there is no result to explain or repeat. */
    @Test
    fun `without StrongBox the card has neither the note nor Check again`() {
        interactor.about = AboutWalletPartialState.Success(card(canCheckKeysAgain = false))
        showScreen()
        composeRule.onNodeWithText("https://issuer.example").assertExists()

        composeRule.onNodeWithText(application.getString(R.string.grnetlab_setup_keys_note)).assertDoesNotExist()
        composeRule.onNodeWithText(application.getString(R.string.grnetlab_setup_keys_check_again))
            .assertDoesNotExist()
    }
}
