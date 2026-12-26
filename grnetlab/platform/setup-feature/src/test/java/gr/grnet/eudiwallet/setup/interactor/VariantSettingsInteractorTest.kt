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

package gr.grnet.eudiwallet.setup.interactor

import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.dashboardfeature.ui.settings.model.SettingsItemUi
import eu.europa.ec.dashboardfeature.ui.settings.model.SettingsMenuItemType
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.uilogic.component.ListItemDataUi
import eu.europa.ec.uilogic.component.ListItemMainContentDataUi
import eu.europa.ec.uilogic.component.ListItemSupportingContentDataUi
import gr.grnet.eudiwallet.setup.FakeAppLanguage
import gr.grnet.eudiwallet.setup.R
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.util.Locale
import eu.europa.ec.resourceslogic.R as UpstreamR

class VariantSettingsInteractorTest {
    private val language = FakeAppLanguage()
    private val resources = mock<ResourceProvider> {
        on { getString(UpstreamR.string.dashboard_side_menu_option_change_pin) } doReturn "Change PIN"
        on { getString(R.string.grnetlab_notifications) } doReturn "Notifications"
        on { getString(R.string.grnetlab_notifications_note) } doReturn "what for"
        on { getString(R.string.grnetlab_setup_language) } doReturn "Language"
        on { getString(R.string.grnetlab_setup_language_phone) } doReturn "The phone's language"
        on { getString(R.string.grnetlab_advanced_title) } doReturn "Advanced"
        on { getString(R.string.grnetlab_advanced_note) } doReturn "for tests"
        on { getString(R.string.grnetlab_settings_biometrics_note) } doReturn "instead of the PIN"
        on { getString(R.string.grnetlab_settings_reset_note) } doReturn "every profile"
    }

    private fun item(type: SettingsMenuItemType) = SettingsItemUi(
        type = type,
        data = ListItemDataUi(itemId = type.itemId, mainContentData = ListItemMainContentDataUi.Text(type.name)),
    )

    /** Upstream's rows, by default all of them in its own order. */
    private fun interactor(
        types: List<SettingsMenuItemType> = SettingsMenuItemType.entries - SettingsMenuItemType.VARIANT,
    ) = VariantSettingsInteractor(
        base = mock<SettingsInteractor> {
            on { getAppVersion() } doReturn "2026.12.44"
            on { getSettingsItemsUi(CHANGELOG) } doReturn types.map(::item)
        },
        appLanguage = language,
        resourceProvider = resources,
    )

    private suspend fun rowsOf(interactor: SettingsInteractor) = interactor.getSettingsItemsUi(CHANGELOG)

    private val SettingsItemUi.title get() = (data.mainContentData as ListItemMainContentDataUi.Text).text
    private val SettingsItemUi.note get() = (data.supportingContentData as? ListItemSupportingContentDataUi.Text)?.text

    @Test
    fun `Settings has only what a user sets, with Reset wallet last`() = runTest {
        assertEquals(
            listOf(
                "Change PIN" to null,
                "BIOMETRICS_AUTHENTICATION" to "instead of the PIN",
                "Notifications" to "what for",
                "Language" to "The phone's language",
                "Advanced" to "for tests",
                "RESET_WALLET" to "every profile",
            ),
            rowsOf(interactor()).map { it.title to it.note },
        )
    }

    @Test
    fun `each of ours opens its screen, and upstream's rows do what they did`() = runTest {
        assertEquals(
            listOf(
                SettingsMenuItemType.VARIANT to "QUICK_PIN?pinFlow=UPDATE",
                SettingsMenuItemType.BIOMETRICS_AUTHENTICATION to null,
                SettingsMenuItemType.VARIANT to "GRNETLAB_NOTIFICATIONS",
                SettingsMenuItemType.VARIANT to "GRNETLAB_LANGUAGE",
                SettingsMenuItemType.VARIANT to "GRNETLAB_ADVANCED",
                SettingsMenuItemType.RESET_WALLET to null,
            ),
            rowsOf(interactor()).map { it.type to it.route },
        )
    }

    @Test
    fun `a chosen language is named in itself`() = runTest {
        language.chosen = Locale.forLanguageTag("el")

        assertEquals("Ελληνικά", rowsOf(interactor()).single { it.title == "Language" }.note)
    }

    @Test
    fun `where Android keeps no language per app there is no row for it`() = runTest {
        language.translated = emptyList()

        assertEquals(
            listOf("Change PIN", "BIOMETRICS_AUTHENTICATION", "Notifications", "Advanced", "RESET_WALLET"),
            rowsOf(interactor()).map { it.title },
        )
    }

    @Test
    fun `without upstream's rows ours are still there`() = runTest {
        assertEquals(
            listOf("Change PIN", "Notifications", "Language", "Advanced"),
            rowsOf(interactor(types = emptyList())).map { it.title },
        )
    }

    /** One upstream adds shows among upstream's own; this fails at that update, so that we choose its place. */
    @Test
    fun `every kind of row that upstream has was given its place`() {
        assertEquals(
            listOf(
                "VARIANT",
                "BIOMETRICS_AUTHENTICATION",
                "SHOW_BATCH_ISSUANCE_COUNTER",
                "REGISTRATION_CHECK",
                "DC_API",
                "RETRIEVE_LOGS",
                "CHANGELOG",
                "RESET_WALLET",
            ),
            SettingsMenuItemType.entries.map { it.name },
        )
    }

    @Test
    fun `everything else is upstream's`() {
        assertEquals("2026.12.44", interactor().getAppVersion())
    }

    private companion object {
        const val CHANGELOG = "https://changelog.example"
    }
}
