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

import gr.grnet.eudiwallet.trust.AttestationCategory.NON_QUALIFIED_EAA
import gr.grnet.eudiwallet.trust.AttestationCategory.PID
import gr.grnet.eudiwallet.trust.AttestationCategory.PUB_EAA
import gr.grnet.eudiwallet.trust.AttestationCategory.QEAA
import gr.grnet.eudiwallet.trust.AttestationRule
import gr.grnet.eudiwallet.trust.AttestationType
import gr.grnet.eudiwallet.trust.AttestationType.Mdoc
import gr.grnet.eudiwallet.trust.AttestationType.SdJwtVc
import gr.grnet.eudiwallet.trust.TrustSettings
import gr.grnet.eudiwallet.trust.UntrustedIssuer.REFUSE
import gr.grnet.eudiwallet.trust.UntrustedIssuer.STORE_AND_SHOW

// Whom the wallet trusts in WE BUILD. The rules name the types that the profile's issuers offer, under
// the issuers' own names (read on 2026-12-16; WeBuildTrustTest compares them). A type's category is the
// one its rulebook states, in the text as well as in its heading
// (https://github.com/webuild-consortium/webuild-attestation-rulebooks-catalog, at 436b7da).

/** Person identification data. */
private val PID_TYPES: Set<AttestationType> = setOf(
    // Both issuers'.
    SdJwtVc("urn:eudi:pid:1"),
    // The test bed's.
    Mdoc("urn:eu.europa.ec.eudi:pid:1"),
    SdJwtVc("urn:eu.europa.ec.eudi:pid:1"),
    SdJwtVc("urn:eudi:pid:lsp:1"),
    SdJwtVc("urn:eudi:pid:se:1"),
    SdJwtVc("VerifiablePIDSDJWT"),
    SdJwtVc("VerifiablePIDSDJWTWUA"),
    SdJwtVc("VerifiablePIDSDJWTAttestation"),
    // Moldova's.
    Mdoc("eu.europa.ec.eudi.pid.1"),
    Mdoc("md.gov.wallet.pid.1"),
)

/** The EU company certificate. */
private val PUB_EAA_TYPES: Set<AttestationType> = setOf(SdJwtVc("uri:eu.eudi.eucc.1"))

/** Types whose rulebooks allow all three: qualified, a public body's, non-qualified. */
private val ANY_EAA_TYPES: Set<AttestationType> = setOf(
    // The power of X.
    SdJwtVc("https://credentials.webuild.eu/power-of-x/v7"),
    // A bank account.
    SdJwtVc("https://webuildconsortium.eu/sca/sca-iban/1.0"),
    // Social security, form A1.
    SdJwtVc("VerifiablePortableDocumentA1SDJWT"),
)

/** Types that are non-qualified attestations and nothing else. */
private val NON_QUALIFIED_TYPES: Set<AttestationType> = setOf(
    // The test bed's.
    SdJwtVc("https://webuildconsortium.eu/sca/sca-user/1.0"),
    SdJwtVc("https://webuildconsortium.eu/sca/sca-card-dpc/1.0"),
    SdJwtVc("https://webuildconsortium.eu/credentials/microcredential/1.0"),
    SdJwtVc("VerifiableStudentIDSDJWT"),
    SdJwtVc("VerifiableFerryBoardingPassCredentialSDJWT"),
    SdJwtVc("VerifiablevReceiptSDJWT"),
    SdJwtVc("LoyaltyCard"),
    // Moldova's.
    SdJwtVc("VerifiableMicroCredential"),
)

/**
 * The CAs on WE BUILD's lists, and a rule for each type whose category is known. A type of no rule is
 * stored, and the wallet says that its issuer was not checked: those that the issuers offer without a
 * rulebook or with its category still open are named in grnetlab/pilots/webuild/README.md.
 */
internal val WE_BUILD_TRUST = TrustSettings(
    issuerCas = mapOf(
        PID to PID_CAS,
        PUB_EAA to PUB_EAA_CAS,
        QEAA to QEAA_CAS,
        NON_QUALIFIED_EAA to NON_QUALIFIED_EAA_CAS,
    ),
    accessCas = ACCESS_CAS,
    registrationCas = REGISTRATION_CAS,
    rules = listOf(
        AttestationRule(PID_TYPES, setOf(PID), REFUSE),
        AttestationRule(PUB_EAA_TYPES, setOf(PUB_EAA), REFUSE),
        AttestationRule(ANY_EAA_TYPES, setOf(QEAA, PUB_EAA, NON_QUALIFIED_EAA), STORE_AND_SHOW),
        AttestationRule(NON_QUALIFIED_TYPES, setOf(NON_QUALIFIED_EAA), STORE_AND_SHOW),
    ),
    unlisted = STORE_AND_SHOW,
)
