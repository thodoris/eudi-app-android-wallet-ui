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

/**
 * The servers of the WE BUILD profiles, each address here and nowhere else. What a change of one
 * means for a wallet that is already set up, and how to add a second one:
 * grnetlab/pilots/webuild/README.md, "Change or add a server".
 */
internal object WeBuildServers {
    /**
     * GRNET's wallet provider. WE BUILD's issuers accept the wallet as "GRNET Wallet" while the
     * certificate this server sends is the one on WE BUILD's list of wallet providers.
     */
    const val GRNET_WALLET_PROVIDER = "https://demo.eudiw.grnet.gr/wallet-provider"

    /** The issuer of WE BUILD's Interoperability Test Bed (ITB), run by the University of the Aegean. */
    const val TEST_BED_ISSUER = "https://dev-i4mlab.aegean.gr/rfc-issuer"

    /** The test issuer of Moldova's e-Governance Agency. */
    const val MOLDOVA_ISSUER = "https://wallet.staging.egov.md/sandbox"
}
