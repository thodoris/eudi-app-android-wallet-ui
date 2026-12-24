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
import androidx.annotation.StringRes
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavController
import androidx.test.core.app.ApplicationProvider
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.setup.FakeSetupInteractor.Companion.SECTION
import gr.grnet.eudiwallet.setup.ui.setup.FakeSetupInteractor.Companion.TOOL
import gr.grnet.eudiwallet.setup.ui.setup.model.ToolSection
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

    private fun tappingOpens(row: String, route: String) {
        showScreen()

        composeRule.onNodeWithText(row).performScrollTo().performClick()
        composeRule.waitForIdle()

        verify(navController).navigate(route)
    }

    private fun text(@StringRes id: Int) = context.getString(id)

    /** By what each row says is set now, which only its own row shows. */
    @Test
    fun `the profile's row opens the profiles`() = tappingOpens("First", "GRNETLAB_PROFILES")

    @Test
    fun `the language's row opens the languages`() = tappingOpens("English", "GRNETLAB_LANGUAGE")

    @Test
    fun `the diagnostics' row opens them`() =
        tappingOpens(text(R.string.grnetlab_setup_diagnostics_text), "GRNETLAB_DIAGNOSTICS")

    @Test
    fun `tapping a tool opens its screen`() = tappingOpens(text(TOOL.text), "TOOL_ROUTE")

    @Test
    fun `where Android keeps no language per app there is no row for it`() {
        interactor.shown = interactor.shown.copy(language = null)
        showScreen()
        composeRule.onNodeWithText("First").assertExists()

        composeRule.onNodeWithText(text(R.string.grnetlab_setup_language)).assertDoesNotExist()
    }

    @Test
    fun `each section of tools shows its own title`() {
        interactor.shown = interactor.shown.copy(
            sections = listOf(SECTION, ToolSection(R.string.grnetlab_setup_about, tools = emptyList())),
        )
        showScreen()

        composeRule.onNodeWithText(text(SECTION.title)).assertExists()
        composeRule.onNodeWithText(text(R.string.grnetlab_setup_about)).assertExists()
    }
}
