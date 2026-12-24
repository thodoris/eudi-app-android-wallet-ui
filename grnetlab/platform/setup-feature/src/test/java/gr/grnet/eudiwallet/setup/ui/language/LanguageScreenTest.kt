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

package gr.grnet.eudiwallet.setup.ui.language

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
import gr.grnet.eudiwallet.setup.interactor.LanguagePartialState
import gr.grnet.eudiwallet.setup.ui.language.FakeLanguageInteractor.Companion.GREEK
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
class LanguageScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val interactor = FakeLanguageInteractor()
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    @After
    fun after() = store.clear()

    private fun showScreen() {
        val viewModel = LanguageViewModel(interactor).also { store.put("language", it) }
        composeRule.setContent { LanguageScreen(navController, viewModel) }
    }

    @Test
    fun `the language in use cannot be selected, and tapping another changes to it`() {
        showScreen()
        composeRule.onNodeWithText("The phone's").assertIsNotEnabled()

        composeRule.onNodeWithText("Ελληνικά").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(GREEK), interactor.changes)
        verifyNoInteractions(navController)
    }

    /** Unlike a profile switch that failed, which ends the app: here nothing was changed. */
    @Test
    fun `closing the error of a change that failed shows the languages again`() {
        interactor.result = LanguagePartialState.Failure("not allowed")
        showScreen()
        composeRule.onNodeWithText("Ελληνικά").performClick()
        composeRule.onNodeWithText("not allowed", substring = true).assertIsDisplayed()

        composeRule.onNodeWithContentDescription(context.getString(AppIcons.Close.contentDescriptionId)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Ελληνικά").assertIsDisplayed()
        verifyNoInteractions(navController)
    }
}
