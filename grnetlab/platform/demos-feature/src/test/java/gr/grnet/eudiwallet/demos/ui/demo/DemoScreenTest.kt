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

package gr.grnet.eudiwallet.demos.ui.demo

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavController
import androidx.test.core.app.ApplicationProvider
import gr.grnet.eudiwallet.demos.FakeDemosInteractor
import gr.grnet.eudiwallet.demos.interactor.DemoPartialState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w400dp-h800dp")
class DemoScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val application: Application = ApplicationProvider.getApplicationContext()
    private val interactor = FakeDemosInteractor()
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    @After
    fun after() = store.clear()

    private fun showScreen() {
        val viewModel = DemoViewModel(interactor).also { store.put("demo", it) }
        composeRule.setContent { DemoScreen(navController, viewModel, demoId = "card") }
        composeRule.waitForIdle()
    }

    private fun press(label: String) {
        composeRule.onNodeWithText(label).performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    /** A phone with a browser: without one Android has no app for a page. */
    private fun installBrowser() {
        val browser = ComponentName("org.example.browser", "org.example.browser.Main")
        shadowOf(application.packageManager).run {
            addActivityIfNotPresent(browser)
            addIntentFilterForActivity(
                browser,
                IntentFilter(Intent.ACTION_VIEW).apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    addDataScheme("https")
                },
            )
        }
    }

    @Test
    fun `the preparations show what is ready, and the steps what to notice`() {
        showScreen()

        listOf("The profile", "Done", "A card", "Missing", "Ask for one", "1. Ask", "2. Share", "Only the card")
            .forEach { composeRule.onNodeWithText(it).assertExists() }
    }

    @Test
    fun `what is missing opens the screen that adds it`() {
        showScreen()

        press("Add it")

        verify(navController).navigate("ADD")
    }

    @Test
    fun `a page opens in the browser`() {
        installBrowser()
        showScreen()

        press("Open it")

        val opened = shadowOf(application).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, opened.action)
        assertEquals(Uri.parse("https://example.org"), opened.data)
    }

    @Test
    fun `without a browser the screen says which page to open elsewhere`() {
        shadowOf(application).checkActivities(true)
        showScreen()

        press("Open it")

        composeRule.onNodeWithText("Cannot open https://example.org").assertExists()
    }

    @Test
    fun `a wallet that cannot be read shows the error`() {
        interactor.demo = DemoPartialState.Failure("broken")
        showScreen()

        composeRule.onNodeWithText("broken").assertExists()
    }
}
