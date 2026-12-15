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

package gr.grnet.eudiwallet.trust.adapter

import eu.europa.ec.corelogic.config.ReaderAuthenticationEnforcement
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.eudi.etsi119602.consultation.VerifyJwtSignature
import eu.europa.ec.eudi.etsi1196x2.consultation.SupportedLists
import eu.europa.ec.eudi.iso18013.transfer.readerauth.RevocationPolicy
import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.eudi.wallet.registration.issuer.IssuerRegistrationPolicy
import eu.europa.ec.eudi.wallet.trust.ReaderAuthenticationConfigBuilder
import eu.europa.ec.eudi.wallet.trust.TrustPolicy
import gr.grnet.eudiwallet.trust.TrustSettings
import java.security.cert.CertificateException

/**
 * Makes this wallet configuration trust what [settings] say and nobody else: it replaces every trust
 * source that upstream's configuration sets. wallet-core falls back silently to the central source,
 * the EU's lists, wherever a purpose has no source of its own, so that one is replaced too, by one
 * with no lists.
 *
 * What is not about whom to trust stays as [upstream] has it: whether an unknown verifier is
 * refused, and whether registration certificates are checked. Signed issuer metadata is required,
 * as upstream requires it.
 *
 * @param onUnreadable told of each CA certificate left out because it cannot be read
 */
fun EudiWalletConfig.trustOnly(
    settings: TrustSettings,
    upstream: WalletCoreConfig,
    onUnreadable: (CertificateException) -> Unit,
): EudiWalletConfig {
    val trust = WalletCoreTrust(settings, onUnreadable)
    trustNoLists(trust)
    trustIssuers(trust)
    // Upstream sets this inside its issuer trust block, which the one above replaced. Left out, it
    // would fall back to wallet-core's default, Enabled, whatever the user's setting.
    configureIssuerRegistrationPolicy(
        if (upstream.isRegistrationCheckEnabled) {
            IssuerRegistrationPolicy.Enabled
        } else {
            IssuerRegistrationPolicy.Disabled
        }
    )
    configureReaderAuthentication {
        trustSource(trust.source)
        enforce(upstream.readerAuthenticationEnforcement)
    }
    trustRegistrationCertificates(trust)
    return this
}

/** The central source: no lists, and a check that accepts none, should wallet-core ever load one. */
private fun EudiWalletConfig.trustNoLists(trust: WalletCoreTrust) = configureEtsiTrust {
    loteLocations(SupportedLists())
    classifications(trust.classifications)
    jwtSignatureVerifier(VerifyJwtSignature { VerifyJwtSignature.Outcome.NotVerified(cause = null) })
}

/**
 * The issuers of attestations and the signers of their status lists. As in upstream's demo, a
 * status list of an unknown signer is accepted: wallet-core logs it and the app shows nothing.
 */
private fun EudiWalletConfig.trustIssuers(trust: WalletCoreTrust) {
    configureIssuerTrust {
        trustSource(trust.source)
        classifications(trust.classifications)
        policy(trust.issuerPolicy)
        requireSignedMetadata()
    }
    configureDocumentStatusResolver {
        configureTrust {
            trustSource(trust.source)
            classifications(trust.classifications)
            policy { default(TrustPolicy.Action.INFORM) }
        }
    }
}

/**
 * Who signs the registration certificates of issuers and of verifiers. wallet-core takes no empty
 * list here; without one it asks the central source, which has no lists, so nobody is trusted.
 * CAs that upstream's configuration had set here would stay; it sets none, and
 * BuiltInProfilesConfigTest fails when a release does.
 */
private fun EudiWalletConfig.trustRegistrationCertificates(trust: WalletCoreTrust) {
    val cas = trust.registrationCas.ifEmpty { return }
    configureIssuerRegistrationTrust(cas, revocationPolicy = RevocationPolicy.NoCheck)
    configureWrpRegistrationTrust(cas, revocationPolicy = RevocationPolicy.NoCheck)
}

/** As upstream's own mapping (core-logic, ReaderAuthenticationExtensions.kt), which is internal. */
private fun ReaderAuthenticationConfigBuilder.enforce(enforcement: ReaderAuthenticationEnforcement) =
    when (enforcement) {
        ReaderAuthenticationEnforcement.DO_NOT_ENFORCE -> doNotEnforce()
        ReaderAuthenticationEnforcement.ENFORCE_IF_PRESENT -> enforceIfPresent()
        ReaderAuthenticationEnforcement.ALWAYS_REQUIRE -> alwaysRequire()
    }
