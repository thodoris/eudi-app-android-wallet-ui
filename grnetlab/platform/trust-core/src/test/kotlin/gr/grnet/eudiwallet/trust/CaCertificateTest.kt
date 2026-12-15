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

import java.security.cert.CertificateException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * The certificates in `certificates/` were made for this test (their keys were never kept), for
 * 100 years: `openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -keyout
 * /dev/null -days 36500 -subj "/CN=Test CA" -addext "basicConstraints=critical,CA:TRUE"`, and the
 * same with "CA:FALSE".
 */
class CaCertificateTest {
    private val ca = CaCertificate(label = "the test CA", pem = read("ca.pem"), sha256 = CA_SHA256)

    private fun read(name: String): String =
        checkNotNull(javaClass.getResource("/certificates/$name")) { "no certificates/$name" }.readText()

    private fun failureOf(certificate: CaCertificate): String {
        val message = assertFailsWith<CertificateException> { certificate.parse() }.message.orEmpty()
        assertTrue(message.startsWith("the test CA: "), message)
        return message
    }

    @Test
    fun `the certificate of a CA with its fingerprint is read`() {
        assertEquals("CN=Test CA", ca.parse().subjectX500Principal.name)
    }

    @Test
    fun `indentation and blank lines around the PEM text do not matter`() {
        assertEquals(ca.parse(), ca.copy(pem = ca.pem.prependIndent() + "\n").parse())
    }

    @Test
    fun `another certificate than the one meant is refused, with both fingerprints`() {
        val message = failureOf(ca.copy(sha256 = NOT_A_CA_SHA256))

        assertTrue(CA_SHA256 in message && NOT_A_CA_SHA256 in message, message)
    }

    @Test
    fun `a certificate that is not a CA's is refused`() {
        val message = failureOf(ca.copy(pem = read("not-a-ca.pem"), sha256 = NOT_A_CA_SHA256))

        assertTrue("not the certificate of a CA" in message, message)
    }

    @Test
    fun `a text that is not one PEM certificate is refused`() {
        val base64 = ca.pem.lines().drop(1).dropLast(2).joinToString("\n")
        val texts = mapOf(
            "empty" to "",
            "no header" to base64,
            "two certificates" to ca.pem + ca.pem,
            "cut in the middle of a character group" to
                "-----BEGIN CERTIFICATE-----\n${base64.take(5)}\n-----END CERTIFICATE-----",
        )
        texts.forEach { (what, pem) ->
            assertTrue("not one certificate in PEM form" in failureOf(ca.copy(pem = pem)), what)
        }
    }

    @Test
    fun `a certificate that is not valid DER is refused though its fingerprint is right`() {
        assertFailsWith<CertificateException> {
            ca.copy(
                pem = "-----BEGIN CERTIFICATE-----\nAAAA\n-----END CERTIFICATE-----",
                sha256 = THREE_ZERO_BYTES_SHA256,
            ).parse()
        }
    }

    private companion object {
        const val CA_SHA256 =
            "D5:76:EB:87:E7:3F:FB:C5:53:AC:5F:19:82:25:9F:C6:80:CA:74:39:99:8D:AE:CC:5A:29:4F:4B:B1:83:2F:5A"
        const val NOT_A_CA_SHA256 =
            "63:77:65:3B:96:2A:A0:30:7F:78:5D:30:46:50:58:B6:12:B7:D3:60:6E:83:7D:16:5E:C0:87:71:CA:28:61:04"

        /** Of what "AAAA" decodes to. */
        const val THREE_ZERO_BYTES_SHA256 =
            "70:9E:80:C8:84:87:A2:41:1E:1E:E4:DF:B9:F2:2A:86:14:92:D2:0C:47:65:15:0C:0C:79:4A:BD:70:F8:14:7C"
    }
}
