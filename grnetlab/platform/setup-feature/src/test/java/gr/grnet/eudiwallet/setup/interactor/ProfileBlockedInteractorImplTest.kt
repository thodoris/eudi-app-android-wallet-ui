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
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.setup.FakeSwitchInteractor
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileBlockedInteractorImplTest {
    private val switch = FakeSwitchInteractor()
    private val interactor = ProfileBlockedInteractorImpl(
        active = ActiveProfile.Unknown(ProfileId("we-build")),
        profiles = BuiltInProfiles.ALL,
        switch = switch,
    )

    @Test
    fun `the stored profile's id is the one this build does not have`() {
        assertEquals("we-build", interactor.getStoredProfileId())
    }

    @Test
    fun `every profile of this build may be chosen, none is active`() {
        assertEquals(BuiltInProfiles.ALL.map { it.name }, interactor.getProfiles().map { it.name })
        assertTrue(interactor.getProfiles().none { it.isActive })
    }

    @Test
    fun `the switch is the one every screen uses`() = runTest {
        assertEquals(ProfileSwitchPartialState.Restarting, interactor.switchTo("upstream-dev"))
        assertEquals(listOf("switchTo upstream-dev"), switch.calls)
    }
}
