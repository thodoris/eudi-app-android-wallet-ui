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

package gr.grnet.eudiwallet.keyprotection

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeyProtectionRuleTest {
    private fun placement(declared: Boolean, latest: StrongBoxCheckResult?) =
        KeyProtectionRule.placement(KeyProtectionState(strongBoxDeclared = declared, latestResult = latest))

    @Test
    fun `a phone that does not declare StrongBox keeps upstream's settings, whatever is stored`() {
        (StrongBoxCheckResult.entries + null).forEach { latest ->
            assertEquals(KeyPlacement.UPSTREAM, placement(declared = false, latest = latest), "latest $latest")
        }
    }

    @Test
    fun `a StrongBox that passed keeps upstream's settings`() {
        assertEquals(KeyPlacement.UPSTREAM, placement(declared = true, latest = StrongBoxCheckResult.PASSED))
    }

    @Test
    fun `an inconclusive check keeps upstream's settings, so a fault of ours never moves keys quietly`() {
        assertEquals(KeyPlacement.UPSTREAM, placement(declared = true, latest = StrongBoxCheckResult.INCONCLUSIVE))
    }

    @Test
    fun `a StrongBox that failed puts the keys in the TEE`() {
        assertEquals(KeyPlacement.TEE, placement(declared = true, latest = StrongBoxCheckResult.FAILED))
    }

    @Test
    fun `before any check has finished the keys go to the TEE`() {
        assertEquals(KeyPlacement.TEE, placement(declared = true, latest = null))
    }

    @Test
    fun `the start gate waits only on a phone that declares StrongBox and has no result`() {
        assertTrue(KeyProtectionRule.waitsAtStart(KeyProtectionState(strongBoxDeclared = true, latestResult = null)))
        StrongBoxCheckResult.entries.forEach { latest ->
            assertFalse(
                KeyProtectionRule.waitsAtStart(KeyProtectionState(strongBoxDeclared = true, latestResult = latest)),
                "latest $latest",
            )
        }
        (StrongBoxCheckResult.entries + null).forEach { latest ->
            assertFalse(
                KeyProtectionRule.waitsAtStart(KeyProtectionState(strongBoxDeclared = false, latestResult = latest)),
                "not declared, latest $latest",
            )
        }
    }

    @Test
    fun `the storage names each case of a phone that declares StrongBox`() {
        val named = (StrongBoxCheckResult.entries + null).associateWith { latest ->
            KeyProtectionRule.storage(KeyProtectionState(strongBoxDeclared = true, latestResult = latest))
        }

        assertEquals(
            mapOf(
                StrongBoxCheckResult.PASSED to KeyStorage.STRONGBOX,
                StrongBoxCheckResult.FAILED to KeyStorage.TEE_CHECK_FAILED,
                StrongBoxCheckResult.INCONCLUSIVE to KeyStorage.STRONGBOX_CHECK_INCONCLUSIVE,
                null to KeyStorage.TEE_NOT_CHECKED_YET,
            ),
            named,
        )
    }

    @Test
    fun `a phone that does not declare StrongBox makes its keys in the TEE, whatever is stored`() {
        (StrongBoxCheckResult.entries + null).forEach { latest ->
            assertEquals(
                KeyStorage.TEE_NO_STRONGBOX,
                KeyProtectionRule.storage(KeyProtectionState(strongBoxDeclared = false, latestResult = latest)),
                "latest $latest",
            )
        }
    }
}
