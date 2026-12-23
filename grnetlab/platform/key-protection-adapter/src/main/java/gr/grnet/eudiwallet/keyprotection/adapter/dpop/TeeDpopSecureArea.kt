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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.multipaz.context.initializeApplication
import org.multipaz.crypto.Algorithm
import org.multipaz.crypto.EcPublicKey
import org.multipaz.crypto.SecureByteString
import org.multipaz.crypto.Signature
import org.multipaz.prompt.Reason
import org.multipaz.securearea.AndroidKeystoreSecureArea
import org.multipaz.securearea.BatchCreateKeyResult
import org.multipaz.securearea.CreateKeySettings
import org.multipaz.securearea.KeyInfo
import org.multipaz.securearea.KeyUnlockData
import org.multipaz.securearea.SecureArea
import org.multipaz.storage.android.AndroidStorage
import java.io.File

/**
 * The secure area of the DPoP keys when they go to the TEE: wallet-core's own for
 * `DPopConfig.Default` (multipaz's Android keystore secure area over `noBackupFilesDir/dpop_metadata`,
 * partition "default"), so a DPoP key made before still resolves at re-issuance and deferred
 * issuance. It is made at the first suspend call, as multipaz needs. [supportedAlgorithms] is
 * read without one, when an offer is resolved, so it is fixed: ESP256, the algorithm wallet-core
 * picks (multipaz does not count ES256 as a signing algorithm, and issuance would throw). Every
 * call is passed on.
 */
class TeeDpopSecureArea(private val makeInner: suspend () -> SecureArea) : SecureArea {
    private val mutex = Mutex()
    private var made: SecureArea? = null

    private suspend fun inner(): SecureArea = mutex.withLock { made ?: makeInner().also { made = it } }

    override val identifier: String get() = AndroidKeystoreSecureArea.IDENTIFIER

    override val displayName: String get() = "Android Keystore Secure Area (TEE)"

    override val supportedAlgorithms: List<Algorithm> = listOf(Algorithm.ESP256)

    override suspend fun createKey(alias: String?, createKeySettings: CreateKeySettings): KeyInfo =
        inner().createKey(alias, createKeySettings)

    override suspend fun batchCreateKey(numKeys: Int, createKeySettings: CreateKeySettings): BatchCreateKeyResult =
        inner().batchCreateKey(numKeys, createKeySettings)

    override suspend fun deleteKey(alias: String) = inner().deleteKey(alias)

    override suspend fun sign(alias: String, dataToSign: ByteArray, unlockReason: Reason): Signature =
        inner().sign(alias, dataToSign, unlockReason)

    override suspend fun keyAgreement(alias: String, otherKey: EcPublicKey, unlockReason: Reason): SecureByteString =
        inner().keyAgreement(alias, otherKey, unlockReason)

    override suspend fun kemDecapsulate(alias: String, ciphertext: ByteArray, unlockReason: Reason): SecureByteString =
        inner().kemDecapsulate(alias, ciphertext, unlockReason)

    override suspend fun getKeyInfo(alias: String): KeyInfo = inner().getKeyInfo(alias)

    override suspend fun getKeyInvalidated(alias: String): Boolean = inner().getKeyInvalidated(alias)

    override suspend fun unlockKey(alias: String, unlockReason: Reason): List<KeyUnlockData> =
        inner().unlockKey(alias, unlockReason)

    companion object {
        /** `DPopConfig.Default`'s storage file in `noBackupFilesDir` (wallet-core 2.0.0, DPopConfig.kt). */
        const val STORAGE_FILE = "dpop_metadata"

        /** wallet-core's DPoP secure area, made as `DPopConfig.Default` makes it. */
        suspend fun walletCoreDpopSecureArea(context: Context): SecureArea {
            initializeApplication(context.applicationContext)
            return AndroidKeystoreSecureArea.create(AndroidStorage(File(context.noBackupFilesDir, STORAGE_FILE).path))
        }
    }
}
