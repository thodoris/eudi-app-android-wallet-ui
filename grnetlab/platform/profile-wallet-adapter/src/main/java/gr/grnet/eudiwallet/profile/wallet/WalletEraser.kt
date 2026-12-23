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

package gr.grnet.eudiwallet.profile.wallet

import android.database.sqlite.SQLiteDatabase
import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.eudi.wallet.document.DocumentManager
import gr.grnet.eudiwallet.profile.WalletPlace
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.multipaz.document.buildDocumentStore
import org.multipaz.securearea.SecureArea
import org.multipaz.securearea.SecureAreaRepository
import org.multipaz.storage.Storage
import org.multipaz.storage.android.AndroidStorage
import java.io.File

/**
 * Deletes the wallets of the profiles that are not open. [open]'s files are in use by this
 * process and are upstream's reset's to empty. [secureArea]: the keystore over a wallet's storage,
 * as wallet-core makes it.
 */
class WalletEraser(
    private val folder: WalletFolder,
    private val open: WalletPlace,
    private val secureArea: suspend (Storage) -> SecureArea,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Fails at the first wallet that cannot be deleted; running it again goes on from there. */
    suspend fun eraseClosedWallets() = withContext(dispatcher) {
        (folder.all() - folder.of(open)).forEach { erase(it) }
    }

    /** The documents first, one by one: only that deletes their keys from the keystore. */
    private suspend fun erase(wallet: WalletFiles) {
        if (wallet.documents.exists()) deleteDocuments(wallet.documents)
        listOf(wallet.documents, wallet.issuance, wallet.database).forEach { file ->
            SQLiteDatabase.deleteDatabase(file)
            check(!file.exists()) { "${file.name} could not be deleted" }
        }
    }

    /**
     * The ids come from multipaz's store and not from wallet-core's getDocuments, which answers
     * with an empty list when the documents cannot be read.
     */
    private suspend fun deleteDocuments(file: File) {
        SQLiteDatabase.openOrCreateDatabase(file, null).use { database ->
            val storage = AndroidStorage(database)
            val secureAreas = SecureAreaRepository.Builder().add(secureArea(storage)).build()
            val documents = buildDocumentStore(storage, secureAreas) {}
            val manager = DocumentManager {
                setIdentifier(EudiWalletConfig.DEFAULT_DOCUMENT_MANAGER_IDENTIFIER)
                setStorage(storage)
                setSecureAreaRepository(secureAreas)
            }
            documents.listDocumentIds().forEach { id -> manager.deleteDocumentById(id).getOrThrow() }
        }
    }
}
