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

package gr.grnet.eudiwallet.keyprotection.adapter.check

import gr.grnet.eudiwallet.keyprotection.KeyStep
import gr.grnet.eudiwallet.keyprotection.KeyStepFailure
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verifyBlocking
import org.multipaz.crypto.Algorithm
import org.multipaz.crypto.Crypto
import org.multipaz.crypto.EcCurve
import org.multipaz.crypto.EcPublicKey
import org.multipaz.crypto.EcPublicKeyDoubleCoordinate
import org.multipaz.crypto.EcSignature
import org.multipaz.crypto.SignatureVerificationException
import org.multipaz.securearea.AndroidKeystoreCreateKeySettings
import org.multipaz.securearea.CreateKeySettings
import org.multipaz.securearea.KeyAttestation
import org.multipaz.securearea.KeyInfo
import org.multipaz.securearea.SecureArea

class MultipazKeyProbeTest {
    private val publicKey = EcPublicKeyDoubleCoordinate(EcCurve.P256, ByteArray(32), ByteArray(32))
    private val keyInfo = object : KeyInfo("probe-key", Algorithm.ESP256, publicKey, KeyAttestation(publicKey, null)) {}
    private val signature = EcSignature(ByteArray(32), ByteArray(32))
    private val secureArea = mock<SecureArea>()
    private val verified = mutableListOf<Pair<EcPublicKey, EcSignature>>()
    private var verifyError: Throwable? = null
    private val probe = MultipazKeyProbe(secureArea) { key, _, signed ->
        verified += key to signed
        verifyError?.let { throw it }
    }

    private fun keyAndSignatureWork() = secureArea.stub {
        onBlocking { createKey(anyOrNull(), any()) } doReturn keyInfo
        onBlocking { sign(any(), any(), any()) } doReturn signature
    }

    /** The settings the probe asked for, under its own alias for that keystore. */
    private fun askedSettings(strongBox: Boolean): AndroidKeystoreCreateKeySettings {
        val settings = argumentCaptor<CreateKeySettings>()
        verifyBlocking(secureArea) { createKey(eq(MultipazKeyProbe.aliasFor(strongBox)), settings.capture()) }
        return settings.firstValue as AndroidKeystoreCreateKeySettings
    }

    @Test
    fun `every step working gives no failure, verifies the key's own signature and deletes the key`() = runTest {
        keyAndSignatureWork()

        assertNull(probe.probe(strongBox = true))

        val settings = askedSettings(strongBox = true)
        assertTrue(settings.useStrongBox)
        assertEquals(Algorithm.ESP256, settings.algorithm)
        assertEquals(MultipazKeyProbe.CHALLENGE_BYTES, settings.attestationChallenge.size)
        assertFalse(settings.userAuthenticationRequired)
        assertSame(publicKey, verified.single().first)
        assertSame(signature, verified.single().second)
        verifyBlocking(secureArea) { deleteKey("probe-key") }
    }

    @Test
    fun `the TEE control asks for a key without StrongBox`() = runTest {
        keyAndSignatureWork()

        assertNull(probe.probe(strongBox = false))

        assertFalse(askedSettings(strongBox = false).useStrongBox)
    }

    @Test
    fun `the aliases are ours, one per keystore, never one that multipaz generates`() {
        assertEquals("grnetlab_strongbox_check_tee", MultipazKeyProbe.aliasFor(strongBox = false))
        assertEquals("grnetlab_strongbox_check_strongbox", MultipazKeyProbe.aliasFor(strongBox = true))
    }

    @Test
    fun `the real signature check passes the key's own signature and fails at verify on another`() = runTest {
        val privateKey = Crypto.createEcPrivateKey(EcCurve.P256)
        val softwareKey = object : KeyInfo(
            "probe-key",
            Algorithm.ESP256,
            privateKey.publicKey,
            KeyAttestation(privateKey.publicKey, null),
        ) {}
        var signOtherData = false
        secureArea.stub {
            onBlocking { createKey(anyOrNull(), any()) } doReturn softwareKey
            onBlocking { sign(any(), any(), any()) } doSuspendableAnswer { call ->
                val data: ByteArray = call.getArgument(1)
                Crypto.sign(privateKey, Algorithm.ESP256, if (signOtherData) data + byteArrayOf(0) else data)
            }
        }
        val realProbe = MultipazKeyProbe(secureArea)

        assertNull(realProbe.probe(strongBox = true))
        signOtherData = true
        val failure = realProbe.probe(strongBox = true)

        assertEquals(KeyStep.VERIFY, failure?.step)
        assertTrue("${failure?.error}", failure?.error is SignatureVerificationException)
    }

    @Test
    fun `a key that cannot be made fails at create, and nothing is deleted`() = runTest {
        val error = IllegalStateException("Error creating key")
        secureArea.stub { onBlocking { createKey(anyOrNull(), any()) } doThrow error }

        assertEquals(KeyStepFailure(KeyStep.CREATE, error), probe.probe(strongBox = true))

        verifyBlocking(secureArea, never()) { deleteKey(any()) }
    }

    @Test
    fun `a signature that cannot be made fails at sign, and the key is deleted`() = runTest {
        val error = IllegalStateException("Error signing")
        secureArea.stub {
            onBlocking { createKey(anyOrNull(), any()) } doReturn keyInfo
            onBlocking { sign(any(), any(), any()) } doThrow error
        }

        assertEquals(KeyStepFailure(KeyStep.SIGN, error), probe.probe(strongBox = true))

        verifyBlocking(secureArea) { deleteKey("probe-key") }
    }

    @Test
    fun `a signature that does not verify fails at verify, and the key is deleted`() = runTest {
        keyAndSignatureWork()
        val error = IllegalArgumentException("Signature verification failed")
        verifyError = error

        assertEquals(KeyStepFailure(KeyStep.VERIFY, error), probe.probe(strongBox = true))

        verifyBlocking(secureArea) { deleteKey("probe-key") }
    }
}
