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

import android.content.Context
import gr.grnet.eudiwallet.keyprotection.KeyStep
import gr.grnet.eudiwallet.keyprotection.KeyStepFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.io.bytestring.ByteString
import org.multipaz.context.initializeApplication
import org.multipaz.crypto.Algorithm
import org.multipaz.crypto.Crypto
import org.multipaz.crypto.PublicKey
import org.multipaz.crypto.Signature
import org.multipaz.crypto.checkSignature
import org.multipaz.securearea.AndroidKeystoreSecureArea
import org.multipaz.securearea.SecureArea
import org.multipaz.securearea.buildAndroidKeystoreCreateKeySettings
import org.multipaz.storage.ephemeral.EphemeralStorage
import kotlin.random.Random

/**
 * The probe on multipaz's Android keystore secure area, with key settings as wallet-core makes
 * its document and DPoP keys: ES256 (ESP256), an attestation challenge, no user authentication,
 * StrongBox on or off, under an alias of our own ([aliasFor]). The key is deleted whatever
 * happens after it was made.
 */
class MultipazKeyProbe(
    private val secureArea: SecureArea,
    private val verify: suspend (PublicKey, ByteArray, Signature) -> Unit = { key, message, signature ->
        Crypto.checkSignature(key, message, Algorithm.ESP256, signature)
    },
) : KeyProbe {
    override suspend fun probe(strongBox: Boolean): KeyStepFailure? {
        var alias: String? = null
        return try {
            val key = step(KeyStep.CREATE) {
                val settings = buildAndroidKeystoreCreateKeySettings(ByteString(Random.nextBytes(CHALLENGE_BYTES))) {
                    setAlgorithm(Algorithm.ESP256)
                    setUseStrongBox(strongBox)
                }
                secureArea.createKey(aliasFor(strongBox), settings)
            }
            alias = key.alias
            val message = Random.nextBytes(MESSAGE_BYTES)
            val signature = step(KeyStep.SIGN) { secureArea.sign(key.alias, message) }
            step(KeyStep.VERIFY) { verify(key.publicKey, message, signature) }
            null
        } catch (failed: StepFailedException) {
            failed.failure
        } finally {
            alias?.let { made -> withContext(NonCancellable) { runCatching { secureArea.deleteKey(made) } } }
        }
    }

    private suspend fun <T> step(step: KeyStep, block: suspend () -> T): T =
        runCatching { block() }.getOrElse { error ->
            if (error is CancellationException) throw error
            throw StepFailedException(KeyStepFailure(step, error))
        }

    private class StepFailedException(val failure: KeyStepFailure) : Exception(failure.error)

    companion object {
        /** The size of wallet-core's attestation challenge for document keys. */
        const val CHALLENGE_BYTES = 32
        const val MESSAGE_BYTES = 64

        /**
         * The probe's key alias in each keystore. multipaz 0.103.0 uses a key's alias as its
         * Android Keystore alias, in the app's one keystore with wallet-core's keys; an alias it
         * generates is 12 base64url characters, so ours can never equal one, and a key that a
         * killed check left behind is replaced by the next check's.
         */
        fun aliasFor(strongBox: Boolean): String = "grnetlab_strongbox_check_" + if (strongBox) "strongbox" else "tee"

        /** multipaz needs the application context before its keystore secure area (the first call wins). */
        suspend fun create(context: Context): MultipazKeyProbe {
            initializeApplication(context.applicationContext)
            return MultipazKeyProbe(AndroidKeystoreSecureArea.create(EphemeralStorage()))
        }
    }
}
