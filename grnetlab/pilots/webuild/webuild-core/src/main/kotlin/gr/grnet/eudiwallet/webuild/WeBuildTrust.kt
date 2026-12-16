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

// Whom the wallet trusts in WE BUILD. A type's category is the one its rulebook states
// (https://github.com/webuild-consortium/webuild-attestation-rulebooks-catalog, read at 436b7da);
// the issuers' own names for a type follow the rulebook they belong to. Another type is one line.

/** Person identification data, under every name that the rulebook and the profile's issuers use. */
private val PID_TYPES: Set<AttestationType> = setOf(
    Mdoc("eu.europa.ec.eudi.pid.1"),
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
    Mdoc("md.gov.wallet.pid.1"),
)

/** The EU company certificate. */
private val PUB_EAA_TYPES: Set<AttestationType> = setOf(SdJwtVc("uri:eu.eudi.eucc.1"))

/**
 * Types that may be qualified, a public body's or neither. The rulebooks of the bank account and of
 * form A1 say so only further down, under a heading that says non-qualified.
 */
private val ANY_EAA_TYPES: Set<AttestationType> = setOf(
    // Powers: the EU power of attorney and the power of X.
    SdJwtVc("uri:eu.eudi.eu-poa.1"),
    SdJwtVc("https://credentials.webuild.eu/power-of-x/v7"),
    // A bank account.
    SdJwtVc("https://webuildconsortium.eu/sca/sca-iban/1.0"),
    Mdoc("eu.webuildconsortium.sca.iban.1"),
    // Residence.
    SdJwtVc("eu.europa.ec.eudi.cor.1"),
    Mdoc("eu.europa.ec.eudi.cor.1"),
    // Social security, form A1: the rulebook's name and the test bed's.
    SdJwtVc("eu.we-build.pda1.1"),
    SdJwtVc("VerifiablePortableDocumentA1SDJWT"),
)

/** Types that are non-qualified attestations and nothing else. */
private val NON_QUALIFIED_TYPES: Set<AttestationType> = setOf(
    // Issued by the test bed.
    SdJwtVc("https://webuildconsortium.eu/sca/sca-user/1.0"),
    SdJwtVc("https://webuildconsortium.eu/sca/sca-card-dpc/1.0"),
    SdJwtVc("https://webuildconsortium.eu/credentials/microcredential/1.0"),
    SdJwtVc("VerifiableStudentIDSDJWT"),
    SdJwtVc("VerifiableFerryBoardingPassCredentialSDJWT"),
    SdJwtVc("VerifiablevReceiptSDJWT"),
    SdJwtVc("LoyaltyCard"),
    // Issued by Moldova.
    SdJwtVc("VerifiableMicroCredential"),
    // In a rulebook, issued by neither.
    SdJwtVc("VerifiableStudentID"),
    SdJwtVc("VerifiableVerifiedSkill"),
    SdJwtVc("PWNCredential"),
    SdJwtVc("urn:eu.europa.ec.eudi:ferry_boarding_pass:1"),
    SdJwtVc("urn:eu.europa.ec.eudi:ferry_loyalty_card:1"),
    SdJwtVc("eu.europa.ec.eudi.taxid.1"),
    SdJwtVc("eu.europa.ec.eudi:employee:1"),
    SdJwtVc("eu.we-build.ds-membership.1"),
    SdJwtVc("eu.we-build.ereceipt.1"),
    SdJwtVc("eu.we-build.lei.1"),
    SdJwtVc("eu.we-build:approvedsupplier:1"),
    SdJwtVc("eu.we-build:authorizedserviceprovider:1"),
    SdJwtVc("eu.we-build:einvoice:1"),
    SdJwtVc("eu.we-build:esgcertificate:1"),
    SdJwtVc("eu.we-build:gln:1"),
    SdJwtVc("eu.webuildconsortium.helloworld.v1"),
    Mdoc("eu.webuildconsortium.helloworld.v1"),
    Mdoc("eu.webuildconsortium.ecmr.attestation.V1"),
    Mdoc("eu.webuildconsortium.sca.user.1"),
)

/**
 * The CAs on WE BUILD's lists and a rule for each attestation type with a category the ARF knows.
 * A type of no rule, the business wallet's owner identification (`uri:eu.ebw.oid.1`) among them, is
 * stored, and the wallet says that its issuer was not checked.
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
