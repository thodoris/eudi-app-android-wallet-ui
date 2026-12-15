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

import eu.europa.ec.eudi.etsi1196x2.consultation.CertificationChainValidation
import eu.europa.ec.eudi.etsi1196x2.consultation.IsChainTrustedForEUDIW
import eu.europa.ec.eudi.etsi1196x2.consultation.NonEmptyList
import eu.europa.ec.eudi.etsi1196x2.consultation.ValidateCertificateChainUsingPKIXJvm
import eu.europa.ec.eudi.etsi1196x2.consultation.VerificationContext
import java.security.cert.CertificateException
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate

/**
 * A trust source for wallet-core that answers from fixed lists of CAs, one per context: a chain is
 * trusted when it leads to one of the context's CAs. The check itself is the library's PKIX one,
 * without revocation (grnetlab/docs/adr/0010-*).
 *
 * A context with an empty list trusts nobody. For a context that is not in [casByContext] the
 * answer is null, "not evaluated", as the library's own sources answer.
 */
internal class TrustedCas(
    private val casByContext: Map<VerificationContext, List<X509Certificate>>,
) : IsChainTrustedForEUDIW<List<X509Certificate>, TrustAnchor> {
    private val validate = ValidateCertificateChainUsingPKIXJvm(customization = { isRevocationEnabled = false })

    override suspend fun invoke(
        chain: List<X509Certificate>,
        verificationContext: VerificationContext,
    ): CertificationChainValidation<TrustAnchor>? = casByContext[verificationContext]?.let { cas ->
        if (cas.isEmpty()) {
            CertificationChainValidation.NotTrusted(
                CertificateException("No CA is trusted for $verificationContext")
            )
        } else {
            validate(chain.upToOneOf(cas), NonEmptyList(cas.map { TrustAnchor(it, null) }))
        }
    }

    /**
     * The chain without the trusted CA and what follows it. Some send that CA with their own
     * certificate, and PKIX refuses such a chain when the CA is not self-signed: it looks for who
     * signed the CA. Every signature up to the CA is still checked.
     */
    private fun List<X509Certificate>.upToOneOf(cas: List<X509Certificate>): List<X509Certificate> =
        take(1) + drop(1).takeWhile { it !in cas }
}
