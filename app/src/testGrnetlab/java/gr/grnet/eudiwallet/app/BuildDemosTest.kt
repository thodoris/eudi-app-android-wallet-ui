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

package gr.grnet.eudiwallet.app

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import eu.europa.ec.corelogic.model.DocumentIdentifier
import gr.grnet.eudiwallet.demos.Demo
import gr.grnet.eudiwallet.demos.EuTestDemos
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale
import eu.europa.ec.resourceslogic.R as UpstreamR
import gr.grnet.eudiwallet.demos.R as DemosR
import gr.grnet.eudiwallet.knowndata.R as KnownDataR
import gr.grnet.eudiwallet.setup.R as SetupR

/** The demos of this build beside the profiles and the screens they name. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BuildDemosTest {
    private val application: Context = RuntimeEnvironment.getApplication()

    @Test
    fun eachDemoIsInAProfileOfThisBuild() {
        val profiles = buildProfiles.profiles.map { it.id }

        assertEquals(emptyList<Demo>(), buildDemos.demos.filterNot { it.profile in profiles })
    }

    /** The EU's demos need the EU's trust and issuers, which are upstream's own configuration. */
    @Test
    fun theEuDemosAreInUpstreamsProfileWithUpstreamsId() {
        assertEquals(setOf(BuiltInProfiles.UPSTREAM_DEMO.id), EuTestDemos.ALL.map { it.profile }.toSet())
        assertEquals(
            DocumentIdentifier.MdocPid.formatType,
            EuTestDemos.PROVE_WHO_YOU_ARE.documents.single().type,
        )
    }

    /** A label renamed on a screen, or translated anew, fails here and not before an audience. */
    @Test
    fun theStepsNameTheWalletsButtonsAsItsScreensDo() {
        listOf("en", "el").forEach { language ->
            val screens = screensIn(language)
            val steps = EuTestDemos.PROVE_WHO_YOU_ARE.steps.map { it.text.inLanguage(language) }
            val refusal = EuTestDemos.SAY_NO.steps.map { it.text.inLanguage(language) }

            assertNames(screens, UpstreamR.string.home_screen_authenticate, steps)
            assertNames(screens, UpstreamR.string.home_screen_add_document_option_online, steps)
            assertNames(screens, UpstreamR.string.request_sticky_button_text, steps)
            assertNames(screens, UpstreamR.string.document_success_sticky_button_text, steps)
            assertNames(screens, UpstreamR.string.request_cancel_button_text, refusal)
        }
    }

    @Test
    fun theWayBackNamesEachScreenAsItsTitleDoes() {
        listOf("en", "el").forEach { language ->
            val screens = screensIn(language)
            val wayBack = listOf(screens.getString(DemosR.string.grnetlab_demos_come_back))

            assertNames(screens, UpstreamR.string.dashboard_side_menu_option_settings, wayBack)
            assertNames(screens, SetupR.string.grnetlab_setup_title, wayBack)
            assertNames(screens, DemosR.string.grnetlab_demos_title, wayBack)
        }
    }

    private fun screensIn(language: String): Context = application.createConfigurationContext(
        Configuration(application.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(language))
        },
    )

    /** The explanation opens with that word. */
    @Test
    fun theProofOfAgeQuotesTheExplanationsAnswer() {
        listOf("en", "el").forEach { language ->
            val answer = screensIn(language).getString(KnownDataR.string.grnetlab_known_data_recognition_possibly)
            val notices = EuTestDemos.PROVE_YOUR_AGE.steps.mapNotNull { it.notice?.inLanguage(language) }

            assertQuoted(answer.substringBefore('.'), notices)
        }
    }

    private fun assertNames(screens: Context, label: Int, texts: List<String>) =
        assertQuoted(screens.getString(label), texts)

    /** In quotes, as each language writes them. */
    private fun assertQuoted(label: String, texts: List<String>) =
        assertTrue("$label is not quoted in $texts", texts.any { "“$label”" in it || "«$label»" in it })
}
