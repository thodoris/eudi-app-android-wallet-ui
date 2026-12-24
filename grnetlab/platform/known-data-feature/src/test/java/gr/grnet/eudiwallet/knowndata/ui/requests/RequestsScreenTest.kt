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

package gr.grnet.eudiwallet.knowndata.ui.requests

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavController
import androidx.test.core.app.ApplicationProvider
import gr.grnet.eudiwallet.knowndata.FakeExplanationInteractor
import gr.grnet.eudiwallet.knowndata.FakeExplanationInteractor.Companion.SHOP_REQUEST
import gr.grnet.eudiwallet.knowndata.R
import gr.grnet.eudiwallet.knowndata.interactor.RequestsPartialState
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
class RequestsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val interactor = FakeExplanationInteractor()
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    @After
    fun after() = store.clear()

    private fun showScreen() {
        val viewModel = RequestsViewModel(interactor).also { store.put("requests", it) }
        composeRule.setContent { RequestsScreen(navController, viewModel) }
    }

    @Test
    fun `a request shows what became of it and opens its explanation`() {
        interactor.requests = RequestsPartialState.Success(listOf(SHOP_REQUEST.copy(warning = "Not its own name")))
        showScreen()
        composeRule.onNodeWithText("Today: data sent", substring = true).assertExists()
        composeRule.onNodeWithText("Not its own name", substring = true).assertExists()

        composeRule.onNodeWithText("Shop", substring = true).performClick()
        composeRule.waitForIdle()

        verify(navController).navigate("GRNETLAB_EXPLANATION?requestId=two")
    }

    @Test
    fun `without any request the list says so`() {
        interactor.requests = RequestsPartialState.Success(emptyList())
        showScreen()

        composeRule.onNodeWithText(context.getString(R.string.grnetlab_explain_empty)).assertExists()
    }

    @Test
    fun `a history that cannot be read shows the error`() {
        interactor.requests = RequestsPartialState.Failure("broken")
        showScreen()

        composeRule.onNodeWithText("broken").assertExists()
    }
}
