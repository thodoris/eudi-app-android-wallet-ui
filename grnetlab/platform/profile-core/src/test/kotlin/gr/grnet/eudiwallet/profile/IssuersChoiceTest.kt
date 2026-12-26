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

package gr.grnet.eudiwallet.profile

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class IssuersChoiceTest {
    @Test
    fun `issuers are https addresses in the order given, with a trailing slash where they have one`() {
        val issuers = listOf(
            "https://pilot.example/path/issuer",
            "https://other.example:8443",
            "https://slash.example/",
            "https://slash.example/issuer/",
        )

        assertEquals(issuers, IssuersChoice.Replace(issuers.map(::Issuer)).issuers.map { it.identifier })
    }

    @Test
    fun `an address that can be no issuer identifier is refused by name`() {
        val malformed = listOf(
            "http://pilot.example",
            "https:///issuer",
            "https://pilot.example//",
            "https://pilot.example/issuer?a=b",
            "https://pilot.example/issuer#a",
            "https://pilot.example /issuer",
            "pilot.example",
            "",
        )
        malformed.forEach { address ->
            val error = assertFailsWith<IllegalArgumentException>(address) { Issuer(address) }
            assertTrue("[$address]" in error.message.orEmpty(), error.message)
        }
    }

    @Test
    fun `no issuers, or one named twice, is refused`() {
        assertFailsWith<IllegalArgumentException> { IssuersChoice.Replace(emptyList()) }
        assertFailsWith<IllegalArgumentException> {
            IssuersChoice.Replace(listOf("https://a.example", "https://b.example", "https://a.example").map(::Issuer))
        }
    }

    @Test
    fun `an issuer named twice is refused also when only one of the two states something itself`() {
        val error = assertFailsWith<IllegalArgumentException> {
            IssuersChoice.Replace(
                listOf(Issuer("https://a.example"), Issuer("https://a.example", PushedRequestsChoice.IfSupported)),
            )
        }
        assertTrue("https://a.example" in error.message.orEmpty(), error.message)
    }

    @Test
    fun `an issuer that states nothing is treated as upstream treats its own`() {
        val issuer = Issuer("https://a.example")

        assertEquals(PushedRequestsChoice.Inherit, issuer.pushedRequests)
        assertEquals(ResponseEncryptionChoice.Inherit, issuer.responseEncryption)
    }
}
