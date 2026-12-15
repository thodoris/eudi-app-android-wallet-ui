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

/**
 * Everything a wallet trusts: a complete statement, so it has no default values. A wallet with
 * these settings trusts nobody else, and nobody at all where a list of CAs is empty.
 *
 * @property issuerCas who may sign attestations, per category; a category left out has no issuers
 * @property accessCas who may sign access certificates, with which verifiers sign their requests and
 *   issuers their metadata
 * @property registrationCas who may sign registration certificates, of verifiers and of issuers
 * @property rules the attestation types the wallet knows; a type is in one rule at most
 * @property unlisted what happens to an attestation of a type that no rule names: nobody is trusted
 *   to issue it
 */
data class TrustSettings(
    val issuerCas: Map<AttestationCategory, List<CaCertificate>>,
    val accessCas: List<CaCertificate>,
    val registrationCas: List<CaCertificate>,
    val rules: List<AttestationRule>,
    val unlisted: UntrustedIssuer,
) {
    init {
        val repeated = rules.flatMap { it.types }.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        require(repeated.isEmpty()) { "Attestation types in two rules: $repeated" }
    }
}
