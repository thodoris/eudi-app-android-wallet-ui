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

import gr.grnet.eudiwallet.webuild.TestCertificates.certificate
import gr.grnet.eudiwallet.webuild.TestCertificates.isUnder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeBuildCasTest {
    private val lists = mapOf(
        "pid" to PID_CAS,
        "pub_eaa" to PUB_EAA_CAS,
        "qeaa" to QEAA_CAS,
        "non_qualified_eaa" to NON_QUALIFIED_EAA_CAS,
        "access_certificate" to ACCESS_CAS,
        "registration_certificate" to REGISTRATION_CAS,
    )

    @Test
    fun `every certificate can be read, is a CA's and has its fingerprint`() {
        lists.values.flatten().forEach { it.parse() }
    }

    @Test
    fun `no certificate is twice on a list, and every label names one certificate`() {
        lists.forEach { (name, cas) -> assertEquals(cas.size, cas.map { it.sha256 }.toSet().size, name) }
        val labels = lists.values.flatten().map { it.label }
        assertEquals(labels.distinct(), labels)
    }

    /**
     * The own CAs of five of the six lists have one name, so a certificate in the wrong file would
     * not be seen by eye. The test bed is not on the list for registration certificates.
     */
    @Test
    fun `the first CA of a list signed the test bed's certificate on that list and on no other`() {
        (lists.keys - "registration_certificate").forEach { list ->
            val testBed = certificate("itb-$list")
            val signers = lists.filterValues { cas ->
                runCatching { testBed.verify(cas.first().parse().publicKey) }.isSuccess
            }
            assertEquals(setOf(list), signers.keys)
        }
    }

    @Test
    fun `the test bed's verifier and Moldova's issuer are trusted only through the other CAs on the list`() {
        listOf("itb-verifier-access", "moldova-metadata-access").forEach { name ->
            assertTrue(isUnder(name, ACCESS_CAS), name)
            assertFalse(isUnder(name, ACCESS_CAS.take(1)), "$name under WE BUILD's own CA")
        }
    }

    @Test
    fun `an issuer of attestations has no access certificate by that alone`() {
        listOf("itb-pid", "itb-pub_eaa", "itb-qeaa", "itb-non_qualified_eaa").forEach { name ->
            assertFalse(isUnder(name, ACCESS_CAS), name)
        }
    }
}
