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

package gr.grnet.eudiwallet.keyprotection.adapter.dpop

import android.content.Context
import eu.europa.ec.eudi.wallet.issue.openid4vci.dpop.DPopConfig
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.multipaz.crypto.Algorithm
import org.multipaz.securearea.AndroidKeystoreCreateKeySettings
import org.multipaz.securearea.AndroidKeystoreSecureArea
import org.multipaz.securearea.SecureArea
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.coroutines.Continuation
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

/**
 * Our DPoP settings against wallet-core's own `DPopConfig.Default` on the classpath, so a new
 * wallet-core that changes them fails here, not on a phone.
 */
@RunWith(RobolectricTestRunner::class)
class TeeDpopConfigTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val challenge = ByteArray(DPOP_CHALLENGE_BYTES) { it.toByte() }
    private val offered = listOf(Algorithm.ES256, Algorithm.ESP256)
    private val ours = teeDpopConfig(TeeDpopSecureArea { error("not made in this test") }, challenge)

    /** `DPopConfig.Default.make` is internal: on the JVM it is `make$wallet_core` (wallet-core 1.0.0). */
    private suspend fun walletCoreDefault(): DPopConfig.Custom {
        val make = DPopConfig.Default::class.java.getMethod(
            "make\$wallet_core",
            Context::class.java,
            ByteArray::class.java,
            Continuation::class.java,
        )
        return suspendCoroutineUninterceptedOrReturn<Any?> { continuation ->
            make.invoke(DPopConfig.Default, context, challenge, continuation)
        } as DPopConfig.Custom
    }

    private fun SecureArea.dpopAlgorithm() =
        supportedAlgorithms.first { it.isSigning && it.joseAlgorithmIdentifier != null }

    @Test
    fun `our DPoP settings and storage file are wallet-core's Default ones, with StrongBox off`() = runTest {
        // One call of make in this JVM: multipaz keeps the first application context it is given.
        val sqliteSideFiles = listOf("-journal", "-wal", "-shm")
        val dpopFiles = {
            context.noBackupFilesDir.list().orEmpty().filterNot { name -> sqliteSideFiles.any(name::endsWith) }.toSet()
        }
        assertEquals(emptySet<String>(), dpopFiles())

        val theirs = walletCoreDefault()

        assertEquals(setOf(TeeDpopSecureArea.STORAGE_FILE), dpopFiles())
        assertTrue(TeeDpopSecureArea.walletCoreDpopSecureArea(context) is AndroidKeystoreSecureArea)
        assertEquals("our secure area opens wallet-core's file", setOf(TeeDpopSecureArea.STORAGE_FILE), dpopFiles())
        val their = theirs.createKeySettingsBuilder(offered) as AndroidKeystoreCreateKeySettings
        val our = ours.createKeySettingsBuilder(offered) as AndroidKeystoreCreateKeySettings
        assertEquals(their.algorithm, our.algorithm)
        assertEquals(their.attestationChallenge, our.attestationChallenge)
        assertEquals(their.userAuthenticationRequired, our.userAuthenticationRequired)
        assertEquals(their.userAuthenticationTimeout, our.userAuthenticationTimeout)
        assertEquals(their.userAuthenticationTypes, our.userAuthenticationTypes)
        assertEquals(their.attestKeyAlias, our.attestKeyAlias)
        assertEquals(their.nonce, our.nonce)
        assertEquals(their.validFrom, our.validFrom)
        assertEquals(their.validUntil, our.validUntil)
        assertFalse(our.useStrongBox)
        assertSame(theirs.keyUnlockDataProvider, ours.keyUnlockDataProvider)
        assertEquals(theirs.secureArea.identifier, ours.secureArea.identifier)
        assertEquals(theirs.secureArea.dpopAlgorithm(), ours.secureArea.dpopAlgorithm())
    }

    @Test
    fun `without a signing algorithm no key settings are made`() {
        val refusal = runCatching { ours.createKeySettingsBuilder(listOf(Algorithm.ES256)) }.exceptionOrNull()

        assertTrue("$refusal", refusal is IllegalArgumentException)
    }
}
