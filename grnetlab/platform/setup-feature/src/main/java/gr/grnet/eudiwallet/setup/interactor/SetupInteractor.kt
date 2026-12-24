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

import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.language.model.ownName
import gr.grnet.eudiwallet.setup.ui.profiles.model.shownName
import gr.grnet.eudiwallet.setup.ui.setup.model.SetupMenuUi
import gr.grnet.eudiwallet.setup.ui.setup.model.SetupTools
import gr.grnet.eudiwallet.upstream.language.AppLanguage

/** What the menu "Wallet setup" shows. */
interface SetupInteractor {
    fun getMenu(): SetupMenuUi
}

/** [active]: the profile this process runs with; [tools]: those compiled into the app. */
class SetupInteractorImpl(
    private val active: ActiveProfile,
    private val appLanguage: AppLanguage,
    private val tools: SetupTools,
    private val resourceProvider: ResourceProvider,
) : SetupInteractor {
    override fun getMenu() = SetupMenuUi(
        profile = active.shownName,
        language = if (appLanguage.translated().isEmpty()) null else languageName(),
        sections = tools.sections,
    )

    private fun languageName(): String =
        appLanguage.chosen()?.ownName ?: resourceProvider.getString(R.string.grnetlab_setup_language_phone)
}
