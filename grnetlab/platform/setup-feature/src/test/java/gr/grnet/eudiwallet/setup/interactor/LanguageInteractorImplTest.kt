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
import gr.grnet.eudiwallet.setup.FakeAppLanguage
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.language.model.LanguageUi
import gr.grnet.eudiwallet.upstream.language.LanguageOutcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.util.Locale

class LanguageInteractorImplTest {
    private val greek = Locale.forLanguageTag("el")
    private val language = FakeAppLanguage()
    private val resources = mock<ResourceProvider> {
        on { getString(R.string.grnetlab_setup_language_phone) } doReturn "The phone's language"
        on { getString(R.string.grnetlab_setup_language_failed) } doReturn "The language was not changed."
    }
    private val interactor = LanguageInteractorImpl(language, resources)

    @Test
    fun `the phone's language comes first, and each other is named in itself`() {
        assertEquals(
            listOf(
                LanguageUi(locale = null, name = "The phone's language", isActive = true),
                LanguageUi(locale = greek, name = "Ελληνικά", isActive = false),
                LanguageUi(locale = Locale.ENGLISH, name = "English", isActive = false),
            ),
            interactor.getLanguages(),
        )
    }

    @Test
    fun `only the language chosen is marked`() {
        language.chosen = greek

        assertEquals(listOf("Ελληνικά"), interactor.getLanguages().filter { it.isActive }.map { it.name })
    }

    @Test
    fun `a change goes to the app's language, the phone's as none`() = runTest {
        val (phones, first) = interactor.getLanguages()

        assertEquals(LanguagePartialState.Restarting, interactor.changeTo(first))
        assertEquals(LanguagePartialState.Restarting, interactor.changeTo(phones))

        assertEquals(listOf(greek, null), language.changes)
    }

    @Test
    fun `a change that fails says that nothing changed, and why`() = runTest {
        language.outcome = LanguageOutcome.Failed("SecurityException: no")

        assertEquals(
            LanguagePartialState.Failure("The language was not changed. (SecurityException: no)"),
            interactor.changeTo(interactor.getLanguages().last()),
        )
    }
}
