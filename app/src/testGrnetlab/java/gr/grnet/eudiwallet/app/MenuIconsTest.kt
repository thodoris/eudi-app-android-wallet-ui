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
import eu.europa.ec.dashboardfeature.interactor.DashboardInteractor
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.uilogic.component.AppIcons
import eu.europa.ec.uilogic.component.IconDataUi
import eu.europa.ec.uilogic.component.ListItemDataUi
import eu.europa.ec.uilogic.component.ListItemLeadingContentDataUi
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.setup.interactor.VariantDashboardInteractor
import gr.grnet.eudiwallet.setup.interactor.VariantSettingsInteractor
import gr.grnet.eudiwallet.upstream.language.AppLanguage
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser
import java.util.Locale

/**
 * Our rows in the side menu and in Settings take their icons from upstream's list, and upstream draws
 * a row's icon in one colour: a drawing with a background of another colour shows as a block
 * (grnetlab/docs/adr/0017-*). The rows inside our own pages are not read here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class MenuIconsTest {
    private val texts = mock<ResourceProvider> { on { getString(any()) } doReturn "text" }

    private val sideMenu = VariantDashboardInteractor(
        base = mock<DashboardInteractor> { on { getSideMenuOptions() } doReturn emptyList() },
        active = ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO),
        tools = buildTools,
        resourceProvider = texts,
    )

    private val settings = VariantSettingsInteractor(
        base = mock<SettingsInteractor> { on { getSettingsItemsUi(null) } doReturn emptyList() },
        appLanguage = mock<AppLanguage> { on { translated() } doReturn listOf(Locale.forLanguageTag("el")) },
        resourceProvider = texts,
    )

    private val ListItemDataUi.icon: IconDataUi
        get() = (leadingContentData as ListItemLeadingContentDataUi.Icon).iconData

    /** The colours that the paths of an icon's drawing are filled with. */
    private fun fillsOf(icon: IconDataUi): Set<String> {
        val fills = mutableSetOf<String>()
        RuntimeEnvironment.getApplication().resources.getXml(icon.resourceId).use { parser ->
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == "path") {
                    fills += parser.getAttributeValue(ANDROID_NAMESPACE, "fillColor").orEmpty()
                }
            }
        }
        return fills
    }

    @Test
    fun `each of our rows has an icon drawn in one colour`() = runTest {
        val menuRows = sideMenu.getSideMenuOptions().map { it.data }
        val settingsRows = settings.getSettingsItemsUi(null).map { it.data }
        assertEquals("the profile and this build's tools", 1 + buildTools.tools.size, menuRows.size)
        assertEquals("the rows of ours in Settings", OUR_SETTINGS_ROWS, settingsRows.size)

        (menuRows + settingsRows).map { it.icon }.forEach { icon ->
            assertEquals("${icon.iconKey}: the colours of its drawing", 1, fillsOf(icon).size)
        }
    }

    @Test
    fun `a drawing of more colours is seen`() {
        assertTrue(fillsOf(AppIcons.IdCards).size > 1)
    }

    private companion object {
        /** Change PIN, Notifications, Language and Advanced. */
        const val OUR_SETTINGS_ROWS = 4
        const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
    }
}
