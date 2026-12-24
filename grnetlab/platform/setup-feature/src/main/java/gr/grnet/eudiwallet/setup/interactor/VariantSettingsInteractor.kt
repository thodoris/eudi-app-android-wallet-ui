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
import eu.europa.ec.uilogic.component.AppIcons
import eu.europa.ec.uilogic.component.ListItemDataUi
import eu.europa.ec.uilogic.component.ListItemLeadingContentDataUi
import eu.europa.ec.uilogic.component.ListItemMainContentDataUi
import eu.europa.ec.uilogic.component.ListItemSupportingContentDataUi
import eu.europa.ec.uilogic.component.ListItemTrailingContentDataUi
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import gr.grnet.eudiwallet.setup.ui.profiles.model.shownName

/**
 * Upstream's Settings with our entry (hook H5): the item "Wallet setup" just before "Reset
 * wallet" (at the end if upstream ever drops that item), opening our setup screen and naming the
 * open profile. "Reset wallet" says that it is for every profile (ADR-0012), which upstream's own
 * question does not. "Retrieve logs" is not here: our diagnostics screen has it (ADR-0014).
 * Everything else is upstream's [base].
 */
class VariantSettingsInteractor(
    val base: SettingsInteractor,
    private val active: ActiveProfile,
    private val resourceProvider: ResourceProvider,
) : SettingsInteractor by base {
    override fun getVariantSetupRoute(): String = GrnetlabScreens.Setup.screenRoute

    override suspend fun getSettingsItemsUi(changelogUrl: String?): List<SettingsItemUi> {
        val items = base.getSettingsItemsUi(changelogUrl)
            .filterNot { it.type == SettingsMenuItemType.RETRIEVE_LOGS }
            .map { if (it.type.isReset) it.forEveryProfile() else it }
        val reset = items.indexOfFirst { it.type.isReset }
        return items.toMutableList().apply { add(if (reset >= 0) reset else size, setupItem()) }
    }

    private val SettingsMenuItemType.isReset: Boolean get() = this == SettingsMenuItemType.RESET_WALLET

    private fun SettingsItemUi.forEveryProfile() =
        copy(
            data = data.copy(
                supportingContentData = ListItemSupportingContentDataUi.Text(
                    text = resourceProvider.getString(R.string.grnetlab_settings_reset_note),
                    maxLines = 2,
                ),
            ),
        )

    private fun setupItem() = SettingsItemUi(
        type = SettingsMenuItemType.VARIANT_SETUP,
        data = ListItemDataUi(
            itemId = SettingsMenuItemType.VARIANT_SETUP.itemId,
            mainContentData = ListItemMainContentDataUi.Text(
                text = resourceProvider.getString(R.string.grnetlab_setup_title),
            ),
            supportingContentData = ListItemSupportingContentDataUi.Text(
                text = active.shownName,
            ),
            leadingContentData = ListItemLeadingContentDataUi.Icon(iconData = AppIcons.Settings),
            trailingContentData = ListItemTrailingContentDataUi.Icon(iconData = AppIcons.KeyboardArrowRight),
        ),
    )
}
