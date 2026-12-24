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
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.language.model.LanguageUi
import gr.grnet.eudiwallet.setup.ui.language.model.ownName
import gr.grnet.eudiwallet.upstream.language.AppLanguage
import gr.grnet.eudiwallet.upstream.language.LanguageOutcome

sealed interface LanguagePartialState {
    /** The new language is saved and the app restarts: the screen stays as it is until then. */
    data object Restarting : LanguagePartialState

    /** Nothing was changed. */
    data class Failure(val error: String) : LanguagePartialState
}

/** What the language screen shows, and the change. */
interface LanguageInteractor {
    /** The phone's language first, then each language the app has texts in; the one in use marked. */
    fun getLanguages(): List<LanguageUi>

    suspend fun changeTo(language: LanguageUi): LanguagePartialState
}

class LanguageInteractorImpl(
    private val appLanguage: AppLanguage,
    private val resourceProvider: ResourceProvider,
) : LanguageInteractor {
    override fun getLanguages(): List<LanguageUi> {
        val chosen = appLanguage.chosen()
        val phones = LanguageUi(
            locale = null,
            name = resourceProvider.getString(R.string.grnetlab_setup_language_phone),
            isActive = chosen == null,
        )
        return listOf(phones) + appLanguage.translated().map { locale ->
            LanguageUi(locale = locale, name = locale.ownName, isActive = locale == chosen)
        }
    }

    override suspend fun changeTo(language: LanguageUi): LanguagePartialState =
        when (val outcome = appLanguage.change(language.locale)) {
            LanguageOutcome.Restarting -> LanguagePartialState.Restarting
            is LanguageOutcome.Failed ->
                LanguagePartialState.Failure(
                    "${resourceProvider.getString(R.string.grnetlab_setup_language_failed)} (${outcome.message})",
                )
        }
}
