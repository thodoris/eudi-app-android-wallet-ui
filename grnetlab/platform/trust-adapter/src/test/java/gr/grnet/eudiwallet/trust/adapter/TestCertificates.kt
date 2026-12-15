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

import gr.grnet.eudiwallet.trust.CaCertificate
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

/** The certificates in `certificates/`, by file name. Its `make.sh` made them and says what each is. */
internal object TestCertificates {
    private fun pem(name: String): String =
        checkNotNull(javaClass.getResource("/certificates/$name.pem")) { "no certificates/$name.pem" }.readText()

    fun certificate(name: String): X509Certificate =
        CertificateFactory.getInstance("X.509").generateCertificate(pem(name).byteInputStream()) as X509Certificate

    fun chain(vararg names: String): List<X509Certificate> = names.map { certificate(it) }

    fun ca(name: String): CaCertificate {
        val digest = MessageDigest.getInstance("SHA-256").digest(certificate(name).encoded)
        return CaCertificate(label = name, pem = pem(name), sha256 = digest.joinToString(":") { "%02X".format(it) })
    }
}
