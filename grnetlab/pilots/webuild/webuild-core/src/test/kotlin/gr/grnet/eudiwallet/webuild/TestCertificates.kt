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

import gr.grnet.eudiwallet.trust.CaCertificate
import java.security.cert.CertPathValidator
import java.security.cert.CertPathValidatorException
import java.security.cert.CertificateFactory
import java.security.cert.PKIXParameters
import java.security.cert.TrustAnchor
import java.security.cert.X509Certificate
import java.time.Instant
import java.util.Date

/**
 * Real certificates of WE BUILD's participants, in `certificates/`, all public: the test bed's on
 * five of the lists (`itb-<list>`), the one with which its verifier signs requests
 * (`itb-verifier-access`) and the one with which Moldova's issuer signs its metadata
 * (`moldova-metadata-access`). Taken on 2026-12-15 from the lists and from those servers.
 */
internal object TestCertificates {
    private val factory = CertificateFactory.getInstance("X.509")

    /** A day on which every certificate here is valid, so that the tests do not expire with them. */
    private val day = Date.from(Instant.parse("2026-12-16T12:00:00Z"))

    fun certificate(name: String): X509Certificate =
        checkNotNull(javaClass.getResourceAsStream("/certificates/$name.pem")) { "no certificates/$name.pem" }
            .use { factory.generateCertificate(it) as X509Certificate }

    /** Does the certificate [name] lead to one of [cas]? Java's own check, as the wallet's: without revocation. */
    fun isUnder(name: String, cas: List<CaCertificate>): Boolean =
        cas.isNotEmpty() && refusal(certificate(name), cas) == null

    private fun refusal(certificate: X509Certificate, cas: List<CaCertificate>): CertPathValidatorException? {
        val parameters = PKIXParameters(cas.map { TrustAnchor(it.parse(), null) }.toSet()).apply {
            isRevocationEnabled = false
            date = day
        }
        return try {
            CertPathValidator.getInstance("PKIX").validate(factory.generateCertPath(listOf(certificate)), parameters)
            null
        } catch (error: CertPathValidatorException) {
            error
        }
    }
}
