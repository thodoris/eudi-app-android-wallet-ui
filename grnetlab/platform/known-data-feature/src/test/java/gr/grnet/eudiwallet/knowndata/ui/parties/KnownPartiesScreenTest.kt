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

package gr.grnet.eudiwallet.knowndata.ui.parties

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavController
import androidx.test.core.app.ApplicationProvider
import eu.europa.ec.uilogic.component.AppIcons
import gr.grnet.eudiwallet.knowndata.FakeKnownDataInteractor
import gr.grnet.eudiwallet.knowndata.FakeKnownDataInteractor.Companion.SHOP_ROW
import gr.grnet.eudiwallet.knowndata.R
import gr.grnet.eudiwallet.knowndata.interactor.KnownPartiesPartialState
import kotlinx.coroutines.CompletableDeferred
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
class KnownPartiesScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val interactor = FakeKnownDataInteractor()
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    @After
    fun after() = store.clear()

    private fun showScreen() {
        val viewModel = KnownPartiesViewModel(interactor).also { store.put("parties", it) }
        composeRule.setContent { KnownPartiesScreen(navController, viewModel) }
    }

    @Test
    fun `tapping a party opens its screen`() {
        showScreen()
        composeRule.onNodeWithText("Shared twice").performClick()
        composeRule.waitForIdle()

        verify(navController).navigate("GRNETLAB_KNOWN_DATA_PARTY?sharingId=two")
    }

    @Test
    fun `a party with a doubtful name has the warning`() {
        interactor.parties = KnownPartiesPartialState.Success(listOf(SHOP_ROW.copy(warning = "Name in doubt")))
        showScreen()

        composeRule.onNodeWithText("Name in doubt").assertIsDisplayed()
    }

    @Test
    fun `an empty history says so, once it has been read`() {
        val read = CompletableDeferred<Unit>().also { interactor.readGate = it }
        interactor.parties = KnownPartiesPartialState.Success(emptyList())
        showScreen()
        composeRule.onNodeWithText(context.getString(R.string.grnetlab_known_data_empty)).assertDoesNotExist()

        read.complete(Unit)
        composeRule.waitForIdle()

        composeRule.onNodeWithText(context.getString(R.string.grnetlab_known_data_empty)).assertIsDisplayed()
    }

    @Test
    fun `closing the error leaves the screen`() {
        interactor.parties = KnownPartiesPartialState.Failure("broken")
        showScreen()
        composeRule.onNodeWithText("broken", substring = true).assertIsDisplayed()

        composeRule.onNodeWithContentDescription(context.getString(AppIcons.Close.contentDescriptionId)).performClick()
        composeRule.waitForIdle()

        verify(navController).popBackStack()
    }
}
