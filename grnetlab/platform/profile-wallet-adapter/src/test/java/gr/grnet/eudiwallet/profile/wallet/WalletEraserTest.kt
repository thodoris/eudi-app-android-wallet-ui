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
import eu.europa.ec.eudi.wallet.document.CreateDocumentSettings
import eu.europa.ec.eudi.wallet.document.DocumentManager
import eu.europa.ec.eudi.wallet.document.format.MsoMdocFormat
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.profile.WalletPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.multipaz.securearea.SecureArea
import org.multipaz.securearea.SecureAreaRepository
import org.multipaz.securearea.software.SoftwareCreateKeySettings
import org.multipaz.securearea.software.SoftwareSecureArea
import org.multipaz.storage.Storage
import org.multipaz.storage.android.AndroidStorage
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

/** On real files, with wallet-core's documents; the keys are multipaz's software ones. */
@RunWith(RobolectricTestRunner::class)
class WalletEraserTest {
    private val folder = WalletFolder(RuntimeEnvironment.getApplication())
    private val home = folder.of(WalletPlace.Upstream)
    private val dev = folder.of(WalletPlace.Own(ProfileId("upstream-dev")))
    private val gone = folder.of(WalletPlace.Own(ProfileId("gone")))

    /** Notes the alias of each key it deletes, or refuses to delete any. */
    private class Keys(private val area: SecureArea, private val deleted: MutableList<String>, val refuses: Boolean) :
        SecureArea by area {
        override suspend fun deleteKey(alias: String) {
            check(!refuses) { "keystore busy" }
            deleted += alias
            area.deleteKey(alias)
        }
    }

    private val deletedKeys = mutableListOf<String>()
    private var keystoreRefuses = false

    private fun eraser(open: WalletPlace) = WalletEraser(
        folder = folder,
        open = open,
        secureArea = { storage -> Keys(SoftwareSecureArea.create(storage), deletedKeys, keystoreRefuses) },
        dispatcher = Dispatchers.Unconfined,
    )

    private suspend fun <T> withDocuments(file: File, block: suspend (DocumentManager, SecureArea) -> T): T {
        return SQLiteDatabase.openOrCreateDatabase(file, null).use { database ->
            val storage: Storage = AndroidStorage(database)
            val keys = SoftwareSecureArea.create(storage)
            val manager = DocumentManager {
                setIdentifier(EudiWalletConfig.DEFAULT_DOCUMENT_MANAGER_IDENTIFIER)
                setStorage(storage)
                setSecureAreaRepository(SecureAreaRepository.Builder().add(keys).build())
            }
            block(manager, keys)
        }
    }

    /** A wallet with one document of [keys] keys, and its two other files. */
    private suspend fun fill(wallet: WalletFiles, keys: Int = 1) {
        wallet.documents.parentFile?.mkdirs()
        withDocuments(wallet.documents) { manager, area ->
            manager.createDocument(
                format = MsoMdocFormat(docType = "eu.europa.ec.eudi.pid.1"),
                createSettings = CreateDocumentSettings(
                    secureAreaIdentifier = area.identifier,
                    createKeySettings = SoftwareCreateKeySettings.Builder().build(),
                    credentialPolicy = CreateDocumentSettings.CredentialPolicy.OnceOnly(numberOfCredentials = keys),
                ),
            ).getOrThrow()
        }
        listOf(wallet.issuance, wallet.database).forEach { file ->
            file.parentFile?.mkdirs()
            file.writeText("")
        }
    }

    private fun WalletFiles.remaining() = listOf(documents, issuance, database).filter { it.exists() }

    @Test
    fun `every closed wallet goes with its documents' keys, one of a profile this build lacks too`() = runTest {
        fill(home, keys = 2)
        fill(gone)
        fill(dev)

        eraser(open = WalletPlace.Own(ProfileId("upstream-dev"))).eraseClosedWallets()

        assertEquals(emptyList<File>(), home.remaining() + gone.remaining())
        assertEquals(3, deletedKeys.toSet().size)
        assertEquals(3, dev.remaining().size)
        assertEquals(1, withDocuments(dev.documents) { manager, _ -> manager.getDocuments().size })
    }

    @Test
    fun `with only the open wallet nothing is deleted`() = runTest {
        fill(home)

        eraser(open = WalletPlace.Upstream).eraseClosedWallets()

        assertEquals(3, home.remaining().size)
        assertEquals(emptyList<String>(), deletedKeys)
    }

    @Test
    fun `a wallet with a history but no documents file goes too`() = runTest {
        dev.database.parentFile?.mkdirs()
        dev.database.writeText("")

        eraser(open = WalletPlace.Upstream).eraseClosedWallets()

        assertFalse(dev.database.exists())
    }

    /** The files name the keys, so they must stay while a key is left; a second try then ends it. */
    @Test
    fun `a key that cannot be deleted fails and keeps the files, and running it again goes on`() = runTest {
        fill(dev)
        keystoreRefuses = true

        val result = runCatching { eraser(open = WalletPlace.Upstream).eraseClosedWallets() }

        assertTrue(result.isFailure)
        assertEquals(3, dev.remaining().size)

        keystoreRefuses = false
        eraser(open = WalletPlace.Upstream).eraseClosedWallets()
        assertEquals(emptyList<File>(), dev.remaining())
        assertEquals(1, deletedKeys.size)
    }

    /** wallet-core's getDocuments would answer with an empty list here. */
    @Test
    fun `documents that cannot be read fail instead of counting as none`() = runTest {
        fill(dev)
        SQLiteDatabase.openOrCreateDatabase(dev.documents, null).use { database ->
            // multipaz's table of documents, without the column that holds their ids.
            database.execSQL("DROP TABLE MzDocuments")
            database.execSQL("CREATE TABLE MzDocuments (other TEXT)")
        }

        assertTrue(runCatching { eraser(open = WalletPlace.Upstream).eraseClosedWallets() }.isFailure)
        assertTrue(dev.documents.exists())
    }
}
