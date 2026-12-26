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

package gr.grnet.eudiwallet.webuild

import gr.grnet.eudiwallet.profile.Issuer
import gr.grnet.eudiwallet.profile.IssuersChoice
import gr.grnet.eudiwallet.profile.PushedRequestsChoice
import gr.grnet.eudiwallet.profile.ResponseEncryptionChoice
import kotlin.test.Test
import kotlin.test.assertEquals

class WeBuildProfilesTest {
    @Test
    fun `the profiles' ids never change, whatever server changes, since phones keep them`() {
        assertEquals(listOf("webuild"), WeBuildProfiles.ALL.map { it.id.value })
    }

    @Test
    fun `the issuers are at the addresses that they state for themselves, and only Moldova's states exceptions`() {
        assertEquals(
            IssuersChoice.Replace(
                listOf(
                    Issuer(IssuerMetadata.TEST_BED.address),
                    Issuer(
                        IssuerMetadata.MOLDOVA.address,
                        pushedRequests = PushedRequestsChoice.IfSupported,
                        responseEncryption = ResponseEncryptionChoice.IfSupported,
                    ),
                ),
            ),
            WeBuildProfiles.WE_BUILD.issuers,
        )
    }
}
