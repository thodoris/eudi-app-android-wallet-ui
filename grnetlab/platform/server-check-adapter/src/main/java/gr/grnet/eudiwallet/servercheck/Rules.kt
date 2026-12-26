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

package gr.grnet.eudiwallet.servercheck

import com.nimbusds.jose.JWSAlgorithm
import eu.europa.ec.corelogic.extension.toIssuerRegistrationDomain
import eu.europa.ec.corelogic.model.isBlockedForIssuance
import eu.europa.ec.eudi.openid4vci.CIAuthorizationServerMetadata
import eu.europa.ec.eudi.openid4vci.clientAttestationJWSAlgs
import eu.europa.ec.eudi.openid4vci.clientAttestationPOPJWSAlgs
import eu.europa.ec.eudi.wallet.issue.openid4vci.Offer
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager.ClientAuthenticationType
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager.Config.ParUsage
import java.util.Locale

private const val ATTESTATION_METHOD = "attest_jwt_client_auth"

/**
 * What the library refuses only once a document is requested, read from [server]'s data beforehand:
 * pushed requests (AuthorizationEndpointClient) and wallet attestation (Issuer.kt,
 * ensureSupportedByAuthorizationServer). Null when neither stops the request. LibraryRulesTest holds
 * them against the library's own.
 */
internal fun OpenId4VciManager.Config.misfitWith(server: CIAuthorizationServerMetadata): Verdict? = when {
    parUsage == ParUsage.REQUIRED && server.pushedAuthorizationRequestEndpointURI == null ->
        Verdict.DoesNotFit(Misfit.NO_PUSHED_REQUESTS)

    clientAuthenticationType is ClientAuthenticationType.AttestationBased -> attestationMisfit(server)

    else -> null
}

/**
 * wallet-core signs with the first algorithm of the phone's keystore that the server takes for the proof,
 * and the server must take the same one for the attestation. Every phone has ES256; what happens with a
 * server without it cannot be told from here.
 */
private fun attestationMisfit(server: CIAuthorizationServerMetadata): Verdict? {
    val methods = server.tokenEndpointAuthMethods.orEmpty().map { it.value }
    val attestation = server.clientAttestationJWSAlgs.orEmpty()
    val proof = server.clientAttestationPOPJWSAlgs.orEmpty()
    return when {
        ATTESTATION_METHOD !in methods || attestation.isEmpty() || proof.isEmpty() ->
            Verdict.DoesNotFit(Misfit.NO_WALLET_ATTESTATION)

        JWSAlgorithm.ES256 in attestation && JWSAlgorithm.ES256 in proof -> null

        else -> Verdict.CouldNotTell(
            detail = "attestation: $attestation, proof: $proof",
            reason = Misfit.NO_WALLET_ATTESTATION,
        )
    }
}

/** Upstream's own rule, when the user has turned the check on. The locale changes only names it reads. */
internal fun Offer.registrationMisfit(isChecked: Boolean): Verdict? =
    if (isChecked && issuerRegistration.toIssuerRegistrationDomain(Locale.ENGLISH).isBlockedForIssuance) {
        Verdict.DoesNotFit(Misfit.REGISTRATION)
    } else {
        null
    }
