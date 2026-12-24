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

package gr.grnet.eudiwallet.setup.ui.language

import gr.grnet.eudiwallet.setup.interactor.LanguageInteractor
import gr.grnet.eudiwallet.setup.interactor.LanguagePartialState
import gr.grnet.eudiwallet.setup.ui.language.model.LanguageUi
import java.util.Locale

/** The language screen's interactor for its tests: answers [result] and notes each change. */
class FakeLanguageInteractor(
    var result: LanguagePartialState = LanguagePartialState.Restarting,
) : LanguageInteractor {
    var listed = listOf(PHONES, GREEK)
    val changes = mutableListOf<LanguageUi>()

    override fun getLanguages(): List<LanguageUi> = listed

    override suspend fun changeTo(language: LanguageUi): LanguagePartialState {
        changes += language
        return result
    }

    companion object {
        val PHONES = LanguageUi(locale = null, name = "The phone's", isActive = true)
        val GREEK = LanguageUi(locale = Locale.forLanguageTag("el"), name = "Ελληνικά", isActive = false)
    }
}
