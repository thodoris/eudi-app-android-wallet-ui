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

import gr.grnet.eudiwallet.trust.AttestationType
import gr.grnet.eudiwallet.trust.AttestationType.Mdoc
import gr.grnet.eudiwallet.trust.AttestationType.SdJwtVc
import gr.grnet.eudiwallet.trust.UntrustedIssuer
import gr.grnet.eudiwallet.webuild.TestCertificates.isUnder
import kotlin.test.Test
import kotlin.test.assertEquals

/** What becomes of a new attestation; the stored ones as the wallet shows their issuer. */
private enum class Verdict { VERIFIED, NOT_CONFIRMED, NOT_CHECKED, REFUSED }

/**
 * What the settings say about attestations signed with the test bed's real certificates. That
 * wallet-core does what the settings say is the trust adapter's to test (TrustOnlyTest).
 */
class WeBuildTrustTest {
    private fun verdict(type: AttestationType, signer: String): Verdict {
        val rule = WE_BUILD_TRUST.rules.singleOrNull { type in it.types }
        val cas = rule?.categories.orEmpty().flatMap { WE_BUILD_TRUST.issuerCas.getValue(it) }
        return when {
            isUnder(signer, cas) -> Verdict.VERIFIED
            (rule?.untrusted ?: WE_BUILD_TRUST.unlisted) == UntrustedIssuer.REFUSE -> Verdict.REFUSED
            rule == null -> Verdict.NOT_CHECKED
            else -> Verdict.NOT_CONFIRMED
        }
    }

    /** Each of [types], signed by each signer: verified from those in [verified], [otherwise] from the others. */
    private fun assertVerdicts(types: List<AttestationType>, verified: Set<String>, otherwise: Verdict) {
        types.forEach { type ->
            SIGNERS.forEach { signer ->
                val expected = if (signer in verified) Verdict.VERIFIED else otherwise
                assertEquals(expected, verdict(type, signer), "$type signed with $signer")
            }
        }
    }

    @Test
    fun `the rules and the known gaps are exactly the types that the issuers offer`() {
        val ruled = WE_BUILD_TRUST.rules.flatMap { it.types }.toSet()

        assertEquals(IssuerMetadata.TEST_BED.types + IssuerMetadata.MOLDOVA.types, ruled + WITHOUT_RULE)
        assertEquals(ruled, ruled - WITHOUT_RULE)
    }

    @Test
    fun `a PID, under every name the issuers use, is stored only from a PID provider`() = assertVerdicts(
        types = listOf(
            "urn:eudi:pid:1",
            "urn:eu.europa.ec.eudi:pid:1",
            "urn:eudi:pid:lsp:1",
            "urn:eudi:pid:se:1",
            "VerifiablePIDSDJWT",
            "VerifiablePIDSDJWTWUA",
            "VerifiablePIDSDJWTAttestation",
        ).map(::SdJwtVc) +
            listOf("eu.europa.ec.eudi.pid.1", "urn:eu.europa.ec.eudi:pid:1", "md.gov.wallet.pid.1").map(::Mdoc),
        verified = setOf("itb-pid"),
        otherwise = Verdict.REFUSED,
    )

    @Test
    fun `the company certificate is stored only from a public body's issuer`() = assertVerdicts(
        types = listOf(SdJwtVc("uri:eu.eudi.eucc.1")),
        verified = setOf("itb-pub_eaa"),
        otherwise = Verdict.REFUSED,
    )

    @Test
    fun `a type that may have several categories is verified under each, and kept from anyone else`() = assertVerdicts(
        types = listOf(
            SdJwtVc("https://credentials.webuild.eu/power-of-x/v7"),
            SdJwtVc("https://webuildconsortium.eu/sca/sca-iban/1.0"),
            SdJwtVc("VerifiablePortableDocumentA1SDJWT"),
        ),
        verified = setOf("itb-pub_eaa", "itb-qeaa", "itb-non_qualified_eaa"),
        otherwise = Verdict.NOT_CONFIRMED,
    )

    @Test
    fun `a non-qualified attestation is verified under its list, and kept from anyone else`() = assertVerdicts(
        types = listOf(
            "https://webuildconsortium.eu/sca/sca-user/1.0",
            "https://webuildconsortium.eu/sca/sca-card-dpc/1.0",
            "https://webuildconsortium.eu/credentials/microcredential/1.0",
            "VerifiableStudentIDSDJWT",
            "VerifiableFerryBoardingPassCredentialSDJWT",
            "VerifiablevReceiptSDJWT",
            "LoyaltyCard",
            "VerifiableMicroCredential",
        ).map(::SdJwtVc),
        verified = setOf("itb-non_qualified_eaa"),
        otherwise = Verdict.NOT_CONFIRMED,
    )

    @Test
    fun `a type that no rule names is kept, its issuer not checked`() = assertVerdicts(
        types = WITHOUT_RULE.toList(),
        verified = emptySet(),
        otherwise = Verdict.NOT_CHECKED,
    )

    private companion object {
        /** Offered, but without a rulebook, or with one that leaves the category open (the first). */
        val WITHOUT_RULE: Set<AttestationType> = setOf(
            "uri:eu.ebw.oid.1",
            "VerifiablePortableDocumentA2SDJWT",
            "VerifiableePassportCredentialSDJWT",
            "eu.europa.ec.eudi.photoid.1",
            "eu.europa.ec.eudi.pcd.1",
            "PaymentWalletAttestation",
            "urn:webuild:itb:test:qes-approval:1",
        ).map(::SdJwtVc).toSet()

        val SIGNERS = listOf("itb-pid", "itb-pub_eaa", "itb-qeaa", "itb-non_qualified_eaa", "itb-verifier-access")
    }
}
