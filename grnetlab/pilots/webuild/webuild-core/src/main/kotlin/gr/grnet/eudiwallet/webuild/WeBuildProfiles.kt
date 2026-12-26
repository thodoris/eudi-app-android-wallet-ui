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
import gr.grnet.eudiwallet.profile.PidUseChoice
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.profile.PushedRequestsChoice
import gr.grnet.eudiwallet.profile.ResponseEncryptionChoice
import gr.grnet.eudiwallet.profile.TrustChoice
import gr.grnet.eudiwallet.profile.WalletProviderHostChoice

/** The profiles for the Large Scale Pilot WE BUILD (grnetlab/pilots/webuild/README.md). */
object WeBuildProfiles {
    /**
     * WE BUILD's test bed and Moldova's test issuer, with GRNET's wallet provider; the CAs on WE
     * BUILD's lists and nobody else are trusted. PIDs are reusable because the test bed issues one
     * at a time. The signing service is upstream's.
     */
    val WE_BUILD = Profile(
        id = ProfileId("webuild"),
        name = "WE BUILD",
        issuers = IssuersChoice.Replace(
            listOf(
                Issuer(WeBuildServers.TEST_BED_ISSUER),
                // Its servers offer neither pushed requests nor encrypted answers (README, "Limits").
                Issuer(
                    WeBuildServers.MOLDOVA_ISSUER,
                    pushedRequests = PushedRequestsChoice.IfSupported,
                    responseEncryption = ResponseEncryptionChoice.IfSupported,
                ),
            ),
        ),
        walletProviderHost = WalletProviderHostChoice.Replace(WeBuildServers.GRNET_WALLET_PROVIDER),
        trust = TrustChoice.Replace(WE_BUILD_TRUST),
        pidUse = PidUseChoice.Reusable,
    )

    /** All of them, in the order the screens show them. */
    val ALL: List<Profile> = listOf(WE_BUILD)
}
