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
import eu.europa.ec.eudi.etsi1196x2.consultation.AttestationClassifications
import eu.europa.ec.eudi.etsi1196x2.consultation.AttestationIdentifier
import eu.europa.ec.eudi.etsi1196x2.consultation.CertificationChainValidation
import eu.europa.ec.eudi.etsi1196x2.consultation.IsChainTrustedForAttestation
import eu.europa.ec.eudi.etsi1196x2.consultation.IsChainTrustedForEUDIW
import eu.europa.ec.eudi.etsi1196x2.consultation.VerificationContext
import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.eudi.wallet.statium.DocumentStatusResolverConfigBuilder
import eu.europa.ec.eudi.wallet.trust.EtsiTrustConfigBuilder
import eu.europa.ec.eudi.wallet.trust.IssuerTrustConfigBuilder
import eu.europa.ec.eudi.wallet.trust.ReaderAuthenticationConfigBuilder
import eu.europa.ec.eudi.wallet.trust.StatusListTrustConfigBuilder
import eu.europa.ec.eudi.wallet.trust.TrustPolicy
import gr.grnet.eudiwallet.trust.TrustSettings
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.spy
import org.mockito.kotlin.verify
import java.security.cert.CertificateException
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate

private typealias Source = IsChainTrustedForEUDIW<List<X509Certificate>, TrustAnchor>

/** What becomes of a new attestation; the stored ones as the app shows their issuer. */
internal enum class Verdict { VERIFIED, NOT_CONFIRMED, NOT_PERFORMED, REFUSED }

/**
 * What wallet-core decides under [settings]. It keeps its trust settings to itself, so this records
 * the blocks [trustOnly] gives a real configuration, runs each on a mock of wallet-core's builder,
 * and asks the sources, groups and policies found there in the way wallet-core does
 * (evaluateIssuerTrust, EtsiCertificateChainTrust, EtsiReaderTrustStore, 1.0.0).
 */
internal class RecordedTrust(
    settings: TrustSettings,
    enforcement: ReaderAuthenticationEnforcement = ReaderAuthenticationEnforcement.ENFORCE_IF_PRESENT,
    registrationCheck: Boolean = false,
) {
    val unreadable = mutableListOf<String>()
    val config: EudiWalletConfig = spy(EudiWalletConfig())
    val lists = mock<EtsiTrustConfigBuilder>()
    val issuer = mock<IssuerTrustConfigBuilder>()
    val reader = mock<ReaderAuthenticationConfigBuilder>()
    private val status = mock<StatusListTrustConfigBuilder>()

    init {
        val upstream = mock<WalletCoreConfig> {
            on { readerAuthenticationEnforcement } doReturn enforcement
            on { isRegistrationCheckEnabled } doReturn registrationCheck
        }
        config.trustOnly(settings, upstream) { unreadable += it.message.orEmpty() }

        argumentCaptor<EtsiTrustConfigBuilder.() -> Unit>().apply {
            verify(config).configureEtsiTrust(capture())
            firstValue(lists)
        }
        argumentCaptor<IssuerTrustConfigBuilder.() -> Unit>().apply {
            verify(config).configureIssuerTrust(capture())
            firstValue(issuer)
        }
        argumentCaptor<ReaderAuthenticationConfigBuilder.() -> Unit>().apply {
            verify(config).configureReaderAuthentication(capture())
            firstValue(reader)
        }
        val resolver = mock<DocumentStatusResolverConfigBuilder>()
        argumentCaptor<DocumentStatusResolverConfigBuilder.() -> Unit>().apply {
            verify(config).configureDocumentStatusResolver(capture())
            firstValue(resolver)
        }
        argumentCaptor<StatusListTrustConfigBuilder.() -> Unit>().apply {
            verify(resolver).configureTrust(capture())
            firstValue(status)
        }
    }

    private val issuerSource: Source =
        argumentCaptor<Source>().apply { verify(issuer).trustSource(capture()) }.firstValue
    private val statusSource: Source =
        argumentCaptor<Source>().apply { verify(status).trustSource(capture()) }.firstValue
    private val readerSource: Source =
        argumentCaptor<Source>().apply { verify(reader).trustSource(capture()) }.firstValue

    val issuerGroups: AttestationClassifications =
        argumentCaptor<AttestationClassifications>().apply { verify(issuer).classifications(capture()) }.firstValue
    private val statusGroups: AttestationClassifications =
        argumentCaptor<AttestationClassifications>().apply { verify(status).classifications(capture()) }.firstValue

    private val issuerPolicy = TrustPolicy.build(
        argumentCaptor<TrustPolicy.Builder.() -> Unit>().apply { verify(issuer).policy(capture()) }.firstValue
    )
    private val statusPolicy = TrustPolicy.build(
        argumentCaptor<TrustPolicy.Builder.() -> Unit>().apply { verify(status).policy(capture()) }.firstValue
    )

    /** A new attestation of [type], signed with [chain]. */
    suspend fun newAttestation(type: AttestationIdentifier, chain: List<X509Certificate>): Verdict = verdict(
        result = IsChainTrustedForAttestation(issuerSource, issuerGroups).issuance(chain, type),
        action = issuerPolicy.resolve(type, issuerGroups.contextOf(type)),
    )

    /** The status list of an attestation of [type], signed with [chain]: is its signer known? */
    suspend fun knowsStatusSigner(type: AttestationIdentifier, chain: List<X509Certificate>): Boolean =
        IsChainTrustedForAttestation(statusSource, statusGroups).revocation(chain, type) is
            CertificationChainValidation.Trusted

    /** Whether a status list of an unknown signer is refused; otherwise wallet-core accepts and logs it. */
    fun refusesUnknownStatusSigners(type: AttestationIdentifier): Boolean =
        statusPolicy.resolve(type, statusGroups.statusContextOf(type)) == TrustPolicy.Action.ENFORCE

    /** An issuer's metadata signed with [chain]. */
    suspend fun trustsMetadata(chain: List<X509Certificate>): Boolean = issuerSource.trustsAccess(chain)

    /** A verifier's request signed with [chain]. */
    suspend fun trustsVerifier(chain: List<X509Certificate>): Boolean = readerSource.trustsAccess(chain)

    private suspend fun Source.trustsAccess(chain: List<X509Certificate>): Boolean =
        this(chain, VerificationContext.WalletRelyingPartyAccessCertificate) is CertificationChainValidation.Trusted

    private fun verdict(result: CertificationChainValidation<TrustAnchor>?, action: TrustPolicy.Action): Verdict =
        when {
            result is CertificationChainValidation.Trusted -> Verdict.VERIFIED
            action == TrustPolicy.Action.ENFORCE -> Verdict.REFUSED
            result == null -> Verdict.NOT_PERFORMED
            else -> Verdict.NOT_CONFIRMED
        }

    private fun AttestationClassifications.contextOf(type: AttestationIdentifier): VerificationContext? =
        classify(type)?.fold(
            ifPid = VerificationContext.PID,
            ifPubEaa = VerificationContext.PubEAA,
            ifQEaa = VerificationContext.QEAA,
            ifEaa = { VerificationContext.EAA(it) },
        )

    private fun AttestationClassifications.statusContextOf(type: AttestationIdentifier): VerificationContext? =
        classify(type)?.fold(
            ifPid = VerificationContext.PIDStatus,
            ifPubEaa = VerificationContext.PubEAAStatus,
            ifQEaa = VerificationContext.QEAAStatus,
            ifEaa = { VerificationContext.EAAStatus(it) },
        )
}
