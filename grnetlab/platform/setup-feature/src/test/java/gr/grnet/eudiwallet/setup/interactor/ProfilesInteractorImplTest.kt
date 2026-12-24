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

import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.setup.FakeSwitchInteractor
import gr.grnet.eudiwallet.setup.ui.profiles.model.ProfileUi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfilesInteractorImplTest {
    private val first = Profile(id = ProfileId("first"), name = "First")
    private val second = Profile(id = ProfileId("second"), name = "Second")
    private val switch = FakeSwitchInteractor()

    private fun interactor(active: ActiveProfile) = ProfilesInteractorImpl(active, listOf(first, second), switch)

    @Test
    fun `the profiles keep their order and only the active one is marked`() {
        assertEquals(
            listOf(
                ProfileUi(id = "first", name = "First", isActive = false),
                ProfileUi(id = "second", name = "Second", isActive = true),
            ),
            interactor(ActiveProfile.Known(second)).getProfiles(),
        )
    }

    @Test
    fun `under a stored id this build does not have, no profile is marked`() {
        val interactor = interactor(ActiveProfile.Unknown(ProfileId("gone")))

        assertEquals(listOf(false, false), interactor.getProfiles().map { it.isActive })
    }

    @Test
    fun `the switch is the one every screen uses`() = runTest {
        assertEquals(
            ProfileSwitchPartialState.Restarting,
            interactor(ActiveProfile.Known(first)).switchTo("second"),
        )
        assertEquals(listOf("switchTo second"), switch.calls)
    }
}
