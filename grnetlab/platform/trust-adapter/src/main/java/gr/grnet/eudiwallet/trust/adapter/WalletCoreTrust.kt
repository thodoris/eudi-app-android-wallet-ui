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

import eu.europa.ec.eudi.etsi1196x2.consultation.AttestationClassifications
import eu.europa.ec.eudi.etsi1196x2.consultation.AttestationIdentifier
import eu.europa.ec.eudi.etsi1196x2.consultation.AttestationIdentifierPredicate
import eu.europa.ec.eudi.etsi1196x2.consultation.VerificationContext
import eu.europa.ec.eudi.wallet.trust.TrustPolicy
import gr.grnet.eudiwallet.trust.AttestationCategory
import gr.grnet.eudiwallet.trust.AttestationRule
import gr.grnet.eudiwallet.trust.AttestationType
import gr.grnet.eudiwallet.trust.CaCertificate
import gr.grnet.eudiwallet.trust.TrustSettings
import gr.grnet.eudiwallet.trust.UntrustedIssuer
import java.security.cert.CertificateException
import java.security.cert.X509Certificate

/**
 * [settings] in wallet-core's terms. A CA certificate that cannot be read is left out, and
 * [onUnreadable] is told: the wallet then trusts fewer issuers, and the app still starts.
 */
internal class WalletCoreTrust(
    private val settings: TrustSettings,
    private val onUnreadable: (CertificateException) -> Unit,
) {
    private val issuerCas: Map<AttestationCategory, List<X509Certificate>> =
        AttestationCategory.entries.associateWith { settings.issuerCas[it].orEmpty().readable() }

    /** Who signs registration certificates; wallet-core takes these as a list, not from [source]. */
    val registrationCas: List<X509Certificate> = settings.registrationCas.readable()

    /** Who issues attestations and signs their status lists, and who signs access certificates. */
    val source = TrustedCas(
        buildMap {
            put(VerificationContext.WalletRelyingPartyAccessCertificate, settings.accessCas.readable())
            settings.rules.forEach { rule ->
                val cas = rule.categories.flatMap { issuerCas.getValue(it) }.distinct()
                put(rule.group.issuance, cas)
                put(rule.group.status, cas)
            }
        }
    )

    /** Which attestation type is in which group. A type that no rule names is in none. */
    val classifications = AttestationClassifications(
        pids = typesIn(VerificationContext.PID),
        pubEAAs = typesIn(VerificationContext.PubEAA),
        qEAAs = typesIn(VerificationContext.QEAA),
        eaAs = settings.rules.map { it.group.issuance }
            .filterIsInstance<VerificationContext.EAA>()
            .associate { it.useCase to typesIn(it) },
    )

    /** What happens to a new attestation of an untrusted issuer, per type, so that rules never mix. */
    val issuerPolicy: TrustPolicy.Builder.() -> Unit = {
        default(settings.unlisted.action)
        settings.rules.forEach { rule ->
            rule.types.forEach { forAttestation(it.identifier, rule.untrusted.action) }
        }
    }

    private fun typesIn(group: VerificationContext): AttestationIdentifierPredicate =
        AttestationIdentifierPredicate.any(
            settings.rules.filter { it.group.issuance == group }
                .flatMap { it.types }
                .map { it.identifier }
                .toSet()
        )

    private fun List<CaCertificate>.readable(): List<X509Certificate> = mapNotNull { ca ->
        try {
            ca.parse()
        } catch (error: CertificateException) {
            onUnreadable(error)
            null
        }
    }
}

/** The contexts in which wallet-core asks about a group of types: their issuers, their status lists' signers. */
private data class Group(val issuance: VerificationContext, val status: VerificationContext)

/**
 * wallet-core's group for the rule's types. It has one for each category; types that may have
 * several categories get a group of their own, as it allows for non-qualified ones.
 */
private val AttestationRule.group: Group
    get() = when (categories.singleOrNull()) {
        AttestationCategory.PID -> Group(VerificationContext.PID, VerificationContext.PIDStatus)
        AttestationCategory.PUB_EAA -> Group(VerificationContext.PubEAA, VerificationContext.PubEAAStatus)
        AttestationCategory.QEAA -> Group(VerificationContext.QEAA, VerificationContext.QEAAStatus)
        AttestationCategory.NON_QUALIFIED_EAA, null -> categories.sorted().joinToString("+").let {
            Group(VerificationContext.EAA(it), VerificationContext.EAAStatus(it))
        }
    }

private val AttestationType.identifier: AttestationIdentifier
    get() = when (this) {
        is AttestationType.Mdoc -> AttestationIdentifier.MDoc(docType)
        is AttestationType.SdJwtVc -> AttestationIdentifier.SDJwtVc(vct)
    }

private val UntrustedIssuer.action: TrustPolicy.Action
    get() = when (this) {
        UntrustedIssuer.REFUSE -> TrustPolicy.Action.ENFORCE
        UntrustedIssuer.STORE_AND_SHOW -> TrustPolicy.Action.INFORM
    }
