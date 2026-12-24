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
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.setup.FakeAppLanguage
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.setup.FakeSetupInteractor.Companion.SECTION
import gr.grnet.eudiwallet.setup.ui.setup.model.SetupMenuUi
import gr.grnet.eudiwallet.setup.ui.setup.model.SetupTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.util.Locale

class SetupInteractorImplTest {
    private val language = FakeAppLanguage()
    private val resources = mock<ResourceProvider> {
        on { getString(R.string.grnetlab_setup_language_phone) } doReturn "The phone's language"
    }

    private fun interactor(
        active: ActiveProfile = ActiveProfile.Known(Profile(id = ProfileId("second"), name = "Second")),
    ) = SetupInteractorImpl(active, language, SetupTools(listOf(SECTION)), resources)

    @Test
    fun `the menu names the active profile and has the app's tools`() {
        assertEquals(
            SetupMenuUi(profile = "Second", language = "The phone's language", sections = listOf(SECTION)),
            interactor().getMenu(),
        )
    }

    @Test
    fun `a profile this build does not have is named by its stored id`() {
        assertEquals("gone", interactor(ActiveProfile.Unknown(ProfileId("gone"))).getMenu().profile)
    }

    @Test
    fun `a chosen language is named in itself`() {
        language.chosen = Locale.forLanguageTag("el")

        assertEquals("Ελληνικά", interactor().getMenu().language)
    }

    @Test
    fun `without languages to choose from the menu has none`() {
        language.translated = emptyList()

        assertNull(interactor().getMenu().language)
    }
}
