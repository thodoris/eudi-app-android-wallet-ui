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

package gr.grnet.eudiwallet.knowndata.ui.party

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavController
import androidx.test.core.app.ApplicationProvider
import gr.grnet.eudiwallet.knowndata.FakeKnownDataInteractor
import gr.grnet.eudiwallet.knowndata.FakeKnownDataInteractor.Companion.SHOP
import gr.grnet.eudiwallet.knowndata.R
import gr.grnet.eudiwallet.knowndata.interactor.KnownPartyPartialState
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
class KnownPartyScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val interactor = FakeKnownDataInteractor()
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    @After
    fun after() = store.clear()

    private fun showScreen() {
        val viewModel = KnownPartyViewModel(interactor).also { store.put("party", it) }
        composeRule.setContent { KnownPartyScreen(navController, viewModel, sharingId = "two") }
    }

    @Test
    fun `the screen shows what the party received, why, and whether it could recognise the user`() {
        showScreen()

        listOf(
            "Shop",
            context.getString(R.string.grnetlab_known_data_received, "My ID"),
            "Given name",
            "12 Dec 2026",
            "Possibly, for a reason",
            "Age check",
        ).forEach { composeRule.onNodeWithText(it).assertExists() }
    }

    @Test
    fun `the screen says who the party was, and without purposes has no such section`() {
        interactor.party = KnownPartyPartialState.Success(SHOP.copy(identity = "Known by name", purposes = emptyList()))
        showScreen()

        composeRule.onNodeWithText("Known by name").assertExists()
        composeRule.onNodeWithText(context.getString(R.string.grnetlab_known_data_purposes)).assertDoesNotExist()
    }

    @Test
    fun `tapping a sharing opens upstream's details`() {
        showScreen()

        composeRule.onNodeWithText("yesterday").performScrollTo().performClick()
        composeRule.waitForIdle()

        verify(navController).navigate("TRANSACTION_DETAILS?transactionId=one")
    }
}
