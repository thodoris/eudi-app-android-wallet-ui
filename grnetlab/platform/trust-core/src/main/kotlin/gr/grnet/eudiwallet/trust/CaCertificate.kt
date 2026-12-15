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

import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Base64

/**
 * The certificate of a certificate authority (CA) that a wallet trusts for one purpose.
 *
 * It is text until [parse]: settings are made when the app starts, whatever the active profile,
 * so a certificate that cannot be read must not stop the profiles that do not use it.
 *
 * @property label our name for it in messages; CAs of different lists may share one subject name
 * @property pem one certificate in PEM form
 * @property sha256 the fingerprint as openssl prints it ("56:8C:..."): it shows which certificate
 *   was meant, so a swapped or damaged one is refused
 */
data class CaCertificate(val label: String, val pem: String, val sha256: String) {
    /**
     * The certificate. Fails with a [CertificateException] that names [label] when [pem] is not one
     * PEM certificate, is not the one with the fingerprint [sha256], or is not a CA's.
     */
    @Throws(CertificateException::class)
    fun parse(): X509Certificate {
        val der = der()
        val found = fingerprint(der)
        if (found != sha256) throw CertificateException("$label: SHA-256 is $found, not $sha256")
        val certificate = CertificateFactory.getInstance("X.509").generateCertificate(der.inputStream())
        if (certificate !is X509Certificate || certificate.basicConstraints == NOT_A_CA) {
            throw CertificateException("$label: not the certificate of a CA")
        }
        return certificate
    }

    /** The bytes inside [pem], read here because certificate factories differ in what they accept around them. */
    private fun der(): ByteArray {
        val body = PEM.matchEntire(pem.trim())?.groupValues?.get(1)
            ?: throw CertificateException("$label: not one certificate in PEM form")
        return try {
            Base64.getMimeDecoder().decode(body)
        } catch (error: IllegalArgumentException) {
            throw CertificateException("$label: not one certificate in PEM form", error)
        }
    }

    private fun fingerprint(der: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(der).toHexString(AS_OPENSSL)

    private companion object {
        /** What [X509Certificate.getBasicConstraints] answers for a certificate that is not a CA's. */
        const val NOT_A_CA = -1
        val AS_OPENSSL = HexFormat {
            upperCase = true
            bytes.byteSeparator = ":"
        }
        val PEM = Regex("-----BEGIN CERTIFICATE-----([A-Za-z0-9+/=\\s]+)-----END CERTIFICATE-----")
    }
}
