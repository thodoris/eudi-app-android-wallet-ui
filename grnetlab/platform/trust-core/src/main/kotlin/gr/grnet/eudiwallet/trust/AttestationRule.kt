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

package gr.grnet.eudiwallet.trust

/** The legal kinds of attestation, each with issuers of its own (ARF v3.0.0, annex 2.02, ISSU_07 to ISSU_10). */
enum class AttestationCategory {
    /** Person identification data. */
    PID,

    /** An attestation issued by or for a public body. */
    PUB_EAA,

    /** A qualified attestation. */
    QEAA,

    /** Any other attestation. */
    NON_QUALIFIED_EAA,
}

/** The type of an attestation, as its format names it. */
sealed interface AttestationType {
    /** ISO/IEC 18013-5. */
    data class Mdoc(val docType: String) : AttestationType

    /** SD-JWT VC. */
    data class SdJwtVc(val vct: String) : AttestationType
}

/** What the wallet does with a new attestation whose issuer is not trusted. */
enum class UntrustedIssuer {
    /** The attestation is not stored. */
    REFUSE,

    /**
     * It is stored, and the wallet shows that its issuer is not confirmed, or, for a type that no
     * rule names, that its issuer was not checked.
     */
    STORE_AND_SHOW,
}

/**
 * Who may issue the attestations of some [types], and what happens when someone else did.
 *
 * @property categories the categories the types may have, by their rulebooks: an issuer trusted for
 *   any of them is trusted. A PID is nothing else
 */
data class AttestationRule(
    val types: Set<AttestationType>,
    val categories: Set<AttestationCategory>,
    val untrusted: UntrustedIssuer,
) {
    init {
        require(types.isNotEmpty()) { "A rule names at least one attestation type" }
        require(categories.isNotEmpty()) { "A rule names at least one category: $types" }
        require(AttestationCategory.PID !in categories || categories.size == 1) {
            "A PID has no other category: $types"
        }
    }
}
