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
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class VariantSettingsInteractorTest {
    private val resources = mock<ResourceProvider> {
        on { getString(R.string.grnetlab_setup_title) } doReturn "Wallet setup"
        on { getString(R.string.grnetlab_settings_reset_note) } doReturn "every profile"
    }
    private val active = ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEV)

    private fun item(type: SettingsMenuItemType) = SettingsItemUi(
        type = type,
        data = ListItemDataUi(itemId = type.itemId, mainContentData = ListItemMainContentDataUi.Text(type.name)),
    )

    private fun upstream(vararg types: SettingsMenuItemType) = mock<SettingsInteractor> {
        on { getAppVersion() } doReturn "2026.12.44"
        on { getSettingsItemsUi("https://changelog.example") } doReturn types.map(::item)
    }

    private suspend fun typesOf(interactor: SettingsInteractor) =
        interactor.getSettingsItemsUi("https://changelog.example").map { it.type }

    @Test
    fun `our entry comes just before Reset wallet`() = runTest {
        val interactor = VariantSettingsInteractor(
            upstream(
                SettingsMenuItemType.REGISTRATION_CHECK,
                SettingsMenuItemType.CHANGELOG,
                SettingsMenuItemType.RESET_WALLET,
            ),
            active,
            resources,
        )

        assertEquals(
            listOf(
                SettingsMenuItemType.REGISTRATION_CHECK,
                SettingsMenuItemType.CHANGELOG,
                SettingsMenuItemType.VARIANT_SETUP,
                SettingsMenuItemType.RESET_WALLET,
            ),
            typesOf(interactor),
        )
    }

    @Test
    fun `the log is not here, as the diagnostics screen has it`() = runTest {
        val interactor = VariantSettingsInteractor(
            upstream(SettingsMenuItemType.RETRIEVE_LOGS, SettingsMenuItemType.RESET_WALLET),
            active,
            resources,
        )

        assertEquals(
            listOf(SettingsMenuItemType.VARIANT_SETUP, SettingsMenuItemType.RESET_WALLET),
            typesOf(interactor),
        )
    }

    @Test
    fun `without Reset wallet our entry comes last`() = runTest {
        val interactor = VariantSettingsInteractor(upstream(SettingsMenuItemType.CHANGELOG), active, resources)

        assertEquals(
            listOf(SettingsMenuItemType.CHANGELOG, SettingsMenuItemType.VARIANT_SETUP),
            typesOf(interactor),
        )
    }

    @Test
    fun `our entry is named Wallet setup and opens the setup screen`() = runTest {
        val interactor = VariantSettingsInteractor(upstream(SettingsMenuItemType.RESET_WALLET), active, resources)

        val entry = interactor.getSettingsItemsUi("https://changelog.example").single {
            it.type == SettingsMenuItemType.VARIANT_SETUP
        }

        assertEquals(SettingsMenuItemType.VARIANT_SETUP.itemId, entry.data.itemId)
        assertEquals(ListItemMainContentDataUi.Text("Wallet setup"), entry.data.mainContentData)
        assertEquals(GrnetlabScreens.Setup.screenRoute, interactor.getVariantSetupRoute())
    }

    @Test
    fun `our entry names the open profile, and Reset wallet says it is for every one`() = runTest {
        val interactor = VariantSettingsInteractor(
            upstream(SettingsMenuItemType.CHANGELOG, SettingsMenuItemType.RESET_WALLET),
            active,
            resources,
        )

        val notes = interactor.getSettingsItemsUi("https://changelog.example").associate { item ->
            item.type to (item.data.supportingContentData as? ListItemSupportingContentDataUi.Text)?.text
        }

        assertEquals(
            mapOf(
                SettingsMenuItemType.CHANGELOG to null,
                SettingsMenuItemType.VARIANT_SETUP to "Upstream dev",
                SettingsMenuItemType.RESET_WALLET to "every profile",
            ),
            notes,
        )
    }

    @Test
    fun `everything else is upstream's`() {
        val interactor = VariantSettingsInteractor(upstream(), active, resources)

        assertEquals("2026.12.44", interactor.getAppVersion())
    }
}
