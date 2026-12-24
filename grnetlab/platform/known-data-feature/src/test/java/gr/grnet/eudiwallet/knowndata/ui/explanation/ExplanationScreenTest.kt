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

package gr.grnet.eudiwallet.knowndata.ui.explanation

import android.content.Context
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavController
import androidx.test.core.app.ApplicationProvider
import gr.grnet.eudiwallet.knowndata.FakeExplanationInteractor
import gr.grnet.eudiwallet.knowndata.R
import gr.grnet.eudiwallet.knowndata.interactor.ExplanationPartialState
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w400dp-h800dp")
class ExplanationScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val interactor = FakeExplanationInteractor()
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    @After
    fun after() = store.clear()

    private fun showScreen(requestId: String? = null) {
        val viewModel = ExplanationViewModel(interactor).also { store.put("explanation", it) }
        composeRule.setContent { ExplanationScreen(navController, viewModel, requestId) }
    }

    private fun tap(text: Int) {
        composeRule.onNodeWithText(context.getString(text)).performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `the screen shows who asked, what happened, and each section under a heading`() {
        showScreen()

        composeRule.onNodeWithText(context.getString(R.string.grnetlab_explain_title)).assertExists()
        listOf("Shop", "It asked and you sent", "My ID: Given name", "And no more", "Nobody knows")
            .forEach { composeRule.onNodeWithText(it).assertExists() }
        composeRule.onNodeWithText("Sent").assert(isHeading())
        composeRule.onNodeWithText("Asked by").assert(isHeading())
    }

    @Test
    fun `the details open upstream's record of the request shown`() {
        showScreen()

        tap(R.string.grnetlab_explain_details)

        verify(navController).navigate("TRANSACTION_DETAILS?transactionId=two")
    }

    @Test
    fun `the newest request leads to the others`() {
        showScreen()

        tap(R.string.grnetlab_explain_others)

        verify(navController).navigate("GRNETLAB_REQUESTS")
    }

    @Test
    fun `a request opened from the list does not lead to it again`() {
        showScreen(requestId = "two")
        composeRule.onNodeWithText("Shop").assertExists()

        composeRule.onNodeWithText(context.getString(R.string.grnetlab_explain_others)).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.grnetlab_explain_title)).assertDoesNotExist()
    }

    @Test
    fun `without any request the screen says so`() {
        interactor.explanation = ExplanationPartialState.NotFound
        showScreen()

        composeRule.onNodeWithText(context.getString(R.string.grnetlab_explain_empty)).assertExists()
        composeRule.onNodeWithText(context.getString(R.string.grnetlab_explain_details)).assertDoesNotExist()
    }
}
