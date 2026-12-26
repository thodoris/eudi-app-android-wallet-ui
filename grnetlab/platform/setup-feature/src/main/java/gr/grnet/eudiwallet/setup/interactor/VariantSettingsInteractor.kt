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

import androidx.annotation.StringRes
import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.dashboardfeature.ui.settings.model.SettingsItemUi
import eu.europa.ec.dashboardfeature.ui.settings.model.SettingsMenuItemType
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import eu.europa.ec.uilogic.component.AppIcons
import eu.europa.ec.uilogic.component.IconDataUi
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import gr.grnet.eudiwallet.setup.navigation.changePinRoute
import gr.grnet.eudiwallet.setup.ui.advanced.model.AdvancedSwitch
import gr.grnet.eudiwallet.setup.ui.component.menuRowData
import gr.grnet.eudiwallet.setup.ui.component.noteOf
import gr.grnet.eudiwallet.setup.ui.language.model.ownName
import gr.grnet.eudiwallet.upstream.language.AppLanguage
import eu.europa.ec.resourceslogic.R as UpstreamR

/**
 * Upstream's Settings with only what a user sets (hook H5, grnetlab/docs/adr/0017-*): "Change PIN",
 * upstream's own rows, the language, "Advanced", and "Reset wallet" last. What is for tests or for
 * when something goes wrong is behind "Advanced", and the changelog under "About EUDI Wallet". A row
 * that upstream adds later shows among its own. "Reset wallet" says that it is for every profile
 * (ADR-0012), which upstream's own question does not. Everything else is upstream's [base].
 */
class VariantSettingsInteractor(
    val base: SettingsInteractor,
    private val appLanguage: AppLanguage,
    private val resourceProvider: ResourceProvider,
) : SettingsInteractor by base {
    override suspend fun getSettingsItemsUi(changelogUrl: String?): List<SettingsItemUi> {
        val (reset, others) = base.getSettingsItemsUi(changelogUrl)
            .filterNot { it.type in ON_OTHER_SCREENS }
            .map { it.withOurNote() }
            .partition { it.type == SettingsMenuItemType.RESET_WALLET }
        return buildList {
            add(changePin())
            addAll(others)
            add(notifications())
            if (appLanguage.translated().isNotEmpty()) add(language())
            add(advanced())
            addAll(reset)
        }
    }

    private fun SettingsItemUi.withOurNote(): SettingsItemUi = when (type) {
        SettingsMenuItemType.BIOMETRICS_AUTHENTICATION -> withNote(R.string.grnetlab_settings_biometrics_note)
        SettingsMenuItemType.RESET_WALLET -> withNote(R.string.grnetlab_settings_reset_note)
        else -> this
    }

    private fun SettingsItemUi.withNote(@StringRes note: Int) =
        copy(data = data.copy(supportingContentData = noteOf(text(note))))

    private fun changePin() = ourItem(
        route = changePinRoute(),
        title = UpstreamR.string.dashboard_side_menu_option_change_pin,
        note = null,
        icon = AppIcons.ChangePin,
    )

    /** The note is what they are for, not whether they are on: Settings reads its rows only once. */
    private fun notifications() = ourItem(
        route = GrnetlabScreens.Notifications.screenRoute,
        title = R.string.grnetlab_notifications,
        note = text(R.string.grnetlab_notifications_note),
        icon = AppIcons.Notifications,
    )

    private fun language() = ourItem(
        route = GrnetlabScreens.Language.screenRoute,
        title = R.string.grnetlab_setup_language,
        note = appLanguage.chosen()?.ownName ?: text(R.string.grnetlab_setup_language_phone),
        icon = AppIcons.Message,
    )

    private fun advanced() = ourItem(
        route = GrnetlabScreens.Advanced.screenRoute,
        title = R.string.grnetlab_advanced_title,
        note = text(R.string.grnetlab_advanced_note),
        icon = AppIcons.Settings,
    )

    private fun ourItem(route: String, @StringRes title: Int, note: String?, icon: IconDataUi) = SettingsItemUi(
        type = SettingsMenuItemType.VARIANT,
        data = menuRowData(id = route, title = text(title), note = note, icon = icon),
        route = route,
    )

    private fun text(@StringRes id: Int): String = resourceProvider.getString(id)

    private companion object {
        /** On our pages "Advanced" (with the diagnostics, which have the log) and "About EUDI Wallet". */
        val ON_OTHER_SCREENS: Set<SettingsMenuItemType> = AdvancedSwitch.entries.map { it.type }.toSet() +
            SettingsMenuItemType.RETRIEVE_LOGS + SettingsMenuItemType.CHANGELOG
    }
}
