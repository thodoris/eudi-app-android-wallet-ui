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

package gr.grnet.eudiwallet.setup.ui.about

import android.app.Application
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder
import androidx.test.core.app.ApplicationProvider
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.uilogic.serializer.UiSerializerImpl
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.navigation.trustMarkRoute
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import eu.europa.ec.resourceslogic.R as UpstreamR

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-w400dp-h800dp")
class AboutScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val application: Application = ApplicationProvider.getApplicationContext()
    private val serializer = UiSerializerImpl()
    private val navController = mock<NavController>()
    private val store = ViewModelStore()

    private val trustMark get() = composeRule.onNodeWithText(application.getString(R.string.grnetlab_about_trust_mark))
    private val changelog
        get() = composeRule.onNodeWithText(application.getString(UpstreamR.string.settings_screen_option_changelog))

    @After
    fun after() = store.clear()

    private fun showScreen(changelogUrl: String?) {
        val settings = mock<SettingsInteractor> { on { getChangelogUrl() } doReturn changelogUrl }
        val viewModel = AboutViewModel(settings, serializer).also { store.put("about", it) }
        composeRule.setContent { AboutScreen(navController, viewModel) }
    }

    @Test
    fun `the trust mark's row opens upstream's page`() {
        showScreen(CHANGELOG)

        trustMark.performClick()
        composeRule.waitForIdle()

        verify(navController).navigate(eq(trustMarkRoute(serializer)), any<NavOptionsBuilder.() -> Unit>())
    }

    @Test
    fun `the changelog's row opens it in another app`() {
        showScreen(CHANGELOG)

        changelog.performClick()
        composeRule.waitForIdle()

        val opened = shadowOf(application).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, opened.action)
        assertEquals(CHANGELOG, opened.dataString)
    }

    @Test
    fun `a changelog that no app opens is named`() {
        shadowOf(application).checkActivities(true)
        showScreen(CHANGELOG)

        changelog.performClick()
        composeRule.waitForIdle()

        val message = application.getString(R.string.grnetlab_about_page_not_opened, CHANGELOG)
        composeRule.onNodeWithText(message).assertExists()
    }

    @Test
    fun `without a changelog there is no row for it`() {
        showScreen(changelogUrl = null)

        trustMark.assertIsDisplayed()
        changelog.assertDoesNotExist()
    }

    private companion object {
        const val CHANGELOG = "https://changelog.example"
    }
}
