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

import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.profile.WalletPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class WalletFolderTest {
    private val context = RuntimeEnvironment.getApplication()
    private val folder = WalletFolder(context)
    private val dev = folder.of(WalletPlace.Own(ProfileId("upstream-dev")))
    private val home = folder.of(WalletPlace.Upstream)

    private fun File.create() {
        parentFile?.mkdirs()
        writeText("")
    }

    /** Phones already hold files with these names: changing one would lose a wallet. */
    @Test
    fun `the files keep their names`() {
        assertEquals(File(context.noBackupFilesDir, "EudiWalletDocumentManager.db"), home.documents)
        assertEquals(File(context.noBackupFilesDir, "issuance_metadata.db"), home.issuance)
        assertEquals(context.getDatabasePath("eudi.app.wallet.storage"), home.database)

        val prefix = "grnetlab-upstream-dev."
        assertEquals(File(context.noBackupFilesDir, "${prefix}EudiWalletDocumentManager.db"), dev.documents)
        assertEquals(File(context.noBackupFilesDir, "${prefix}issuance_metadata.db"), dev.issuance)
        assertEquals(context.getDatabasePath("${prefix}eudi.app.wallet.storage"), dev.database)
    }

    @Test
    fun `a phone without a wallet has none`() {
        assertEquals(emptyList<WalletFiles>(), folder.all())
    }

    @Test
    fun `any one file makes a wallet, and each is listed once`() {
        val gone = folder.of(WalletPlace.Own(ProfileId("gone")))
        home.documents.create()
        home.database.create()
        dev.issuance.create()
        gone.database.create()

        assertEquals(setOf(home, dev, gone), folder.all().toSet())
        assertEquals(3, folder.all().size)
    }

    @Test
    fun `other files are no wallets`() {
        listOf("wallet-attest.bin", "dpop_metadata", "EudiWalletDocumentManager.db-journal", "x.issuance_metadata.db")
            .forEach { File(context.noBackupFilesDir, it).create() }

        assertEquals(emptyList<WalletFiles>(), folder.all())
    }

    @Test
    fun `a folder that cannot be read fails`() {
        val databases = checkNotNull(home.database.parentFile)
        databases.deleteRecursively()
        databases.writeText("a file where the folder should be")

        assertThrows(IllegalStateException::class.java) { folder.all() }
    }
}
