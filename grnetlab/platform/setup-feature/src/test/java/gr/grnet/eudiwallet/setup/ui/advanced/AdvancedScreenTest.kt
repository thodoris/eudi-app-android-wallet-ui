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

package gr.grnet.eudiwallet.setup.ui.advanced

import android.content.Context
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder
import androidx.test.core.app.ApplicationProvider
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.advanced.model.AdvancedSwitch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w400dp-h800dp")
class AdvancedScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val interactor = FakeAdvancedInteractor()
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    @After
    fun after() = store.clear()

    private fun tap(row: String) {
        val viewModel = AdvancedViewModel(interactor).also { store.put("advanced", it) }
        composeRule.setContent { AdvancedScreen(navController, viewModel) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(row).performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `tapping a switch's row changes that switch`() {
        tap(AdvancedSwitch.BATCH_ISSUANCE_COUNTER.name)

        assertEquals(setOf(AdvancedSwitch.BATCH_ISSUANCE_COUNTER), interactor.on)
    }

    @Test
    fun `the diagnostics' row opens them`() {
        tap(context.getString(R.string.grnetlab_setup_diagnostics))

        verify(navController).navigate(eq("GRNETLAB_DIAGNOSTICS"), any<NavOptionsBuilder.() -> Unit>())
    }
}
