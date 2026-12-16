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

class WalletProviderHostChoiceTest {
    @Test
    fun `a wallet provider is at an https address, with a port or a path where it has one`() {
        val addresses = listOf(
            "https://provider.example",
            "https://provider.example:8443",
            "https://shared.example/wallet-provider",
            "https://shared.example/pilot/wallet-provider",
        )

        addresses.forEach { assertEquals(it, WalletProviderHostChoice.Replace(it).host) }
    }

    @Test
    fun `an address that upstream's paths cannot follow is refused by name`() {
        val malformed = listOf(
            "https://provider.example/",
            "https://shared.example/wallet-provider/",
            "https://shared.example//wallet-provider",
            "https://provider.example?a=b",
            "https://provider.example#a",
            "https://provider.example ",
            "http://provider.example",
            "provider.example",
            "https://",
            "",
        )

        malformed.forEach { address ->
            val error = assertFailsWith<IllegalArgumentException>(address) { WalletProviderHostChoice.Replace(address) }
            assertTrue("[$address]" in error.message.orEmpty(), error.message)
        }
    }
}
