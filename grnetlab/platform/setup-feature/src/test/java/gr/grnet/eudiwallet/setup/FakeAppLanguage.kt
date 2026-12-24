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

package gr.grnet.eudiwallet.setup

import gr.grnet.eudiwallet.upstream.language.AppLanguage
import gr.grnet.eudiwallet.upstream.language.LanguageOutcome
import java.util.Locale

/** The app's language, for our tests: answers [outcome] and notes each change. */
class FakeAppLanguage : AppLanguage {
    var translated: List<Locale> = listOf(Locale.forLanguageTag("el"), Locale.ENGLISH)
    var chosen: Locale? = null
    var outcome: LanguageOutcome = LanguageOutcome.Restarting
    val changes = mutableListOf<Locale?>()

    override fun translated(): List<Locale> = translated

    override fun chosen(): Locale? = chosen

    override suspend fun change(locale: Locale?): LanguageOutcome {
        changes += locale
        return outcome
    }
}
