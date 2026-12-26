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

package gr.grnet.eudiwallet.servercheck.di

import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.profile.TrustChoice
import gr.grnet.eudiwallet.trust.TrustSettings
import gr.grnet.eudiwallet.trust.UntrustedIssuer
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerCheckAdapterModuleTest {
    @Test
    fun `only a profile that states its own trust has it in the app`() {
        val own = TrustSettings(emptyMap(), emptyList(), emptyList(), emptyList(), UntrustedIssuer.REFUSE)
        val profile = BuiltInProfiles.UPSTREAM_DEMO

        assertTrue(ActiveProfile.Known(profile).trustIsDownloaded)
        assertFalse(ActiveProfile.Known(profile.copy(trust = TrustChoice.Replace(own))).trustIsDownloaded)
        assertTrue(ActiveProfile.Unknown(ProfileId("gone")).trustIsDownloaded)
    }

    @Test
    fun `each check has a key of its own`() = runTest {
        assertNotEquals(temporaryKey().publicKey, temporaryKey().publicKey)
    }
}
