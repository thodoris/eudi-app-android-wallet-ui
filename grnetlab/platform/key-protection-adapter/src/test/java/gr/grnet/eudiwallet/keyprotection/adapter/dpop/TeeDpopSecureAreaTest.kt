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

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.verifyBlocking
import org.multipaz.crypto.Algorithm
import org.multipaz.crypto.EcCurve
import org.multipaz.crypto.EcPublicKeyDoubleCoordinate
import org.multipaz.crypto.EcSignature
import org.multipaz.crypto.SecureByteString
import org.multipaz.prompt.Reason
import org.multipaz.securearea.BatchCreateKeyResult
import org.multipaz.securearea.CreateKeySettings
import org.multipaz.securearea.KeyAttestation
import org.multipaz.securearea.KeyInfo
import org.multipaz.securearea.SecureArea

class TeeDpopSecureAreaTest {
    private val publicKey = EcPublicKeyDoubleCoordinate(EcCurve.P256, ByteArray(32), ByteArray(32))
    private val keyInfo = object : KeyInfo("dpop-key", Algorithm.ESP256, publicKey, KeyAttestation(publicKey, null)) {}
    private val signature = EcSignature(ByteArray(32), ByteArray(32))
    private val settings = mock<CreateKeySettings>()
    private val inner = mock<SecureArea>()
    private var made = 0
    private val area = TeeDpopSecureArea {
        made++
        inner
    }

    @Test
    fun `it offers ESP256 only, which multipaz signs with and names ES256, without making the inner area`() {
        assertEquals(listOf(Algorithm.ESP256), area.supportedAlgorithms)
        assertTrue(Algorithm.ESP256.isSigning)
        assertEquals("ES256", Algorithm.ESP256.joseAlgorithmIdentifier)
        assertFalse("wallet-core would find no DPoP algorithm in ES256", Algorithm.ES256.isSigning)
        assertEquals("AndroidKeystoreSecureArea", area.identifier)
        assertEquals(0, made)
    }

    @Test
    fun `the inner area is made at the first suspend call, once, and every call is passed on`() = runTest {
        val batch = BatchCreateKeyResult(listOf(keyInfo), null)
        val reason = mock<Reason>()
        val agreed = SecureByteString(byteArrayOf(2))
        val decapsulated = SecureByteString(byteArrayOf(4))
        inner.stub {
            on { createKey(null, settings) } doReturn keyInfo
            on { batchCreateKey(2, settings) } doReturn batch
            on { sign("dpop-key", byteArrayOf(1), reason) } doReturn signature
            on { keyAgreement("dpop-key", publicKey, reason) } doReturn agreed
            on { kemDecapsulate("dpop-key", byteArrayOf(3), reason) } doReturn decapsulated
            on { getKeyInfo("dpop-key") } doReturn keyInfo
            on { getKeyInvalidated("dpop-key") } doReturn true
            on { unlockKey("dpop-key", reason) } doReturn emptyList()
        }

        assertSame(keyInfo, area.createKey(null, settings))
        assertSame(batch, area.batchCreateKey(2, settings))
        assertSame(signature, area.sign("dpop-key", byteArrayOf(1), reason))
        assertSame(agreed, area.keyAgreement("dpop-key", publicKey, reason))
        assertSame(decapsulated, area.kemDecapsulate("dpop-key", byteArrayOf(3), reason))
        assertSame(keyInfo, area.getKeyInfo("dpop-key"))
        assertTrue(area.getKeyInvalidated("dpop-key"))
        assertEquals(emptyList<Any>(), area.unlockKey("dpop-key", reason))
        area.deleteKey("dpop-key")

        verifyBlocking(inner) { deleteKey("dpop-key") }
        assertEquals(1, made)
    }

    @Test
    fun `calls at the same time make one inner area`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val waiting = TeeDpopSecureArea {
            made++
            gate.await()
            inner
        }
        inner.stub { on { getKeyInfo(any()) } doReturn keyInfo }

        val first = async { waiting.getKeyInfo("a") }
        val second = async { waiting.getKeyInfo("b") }
        runCurrent()
        gate.complete(Unit)

        assertSame(keyInfo, first.await())
        assertSame(keyInfo, second.await())
        assertEquals(1, made)
    }
}
