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

import androidx.room.Room
import eu.europa.ec.storagelogic.service.DatabaseService
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.profile.WalletPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ProfileDatabaseContextTest {
    private val app = RuntimeEnvironment.getApplication()
    private val folder = WalletFolder(app)
    private val dev = WalletPlace.Own(ProfileId("upstream-dev"))

    private fun contextOf(place: WalletPlace) = ProfileDatabaseContext(app, folder, place)

    /** Upstream's real database class, as provideAppDatabase opens it but for SQLCipher's native library. */
    @Test
    fun `Room keeps upstream's database in the open profile's file`() {
        val database = Room.databaseBuilder(contextOf(dev), DatabaseService::class.java, DatabaseService.DATABASE_NAME)
            .build()
        try {
            database.openHelper.writableDatabase
        } finally {
            database.close()
        }

        assertTrue(folder.of(dev).database.exists())
        assertFalse(folder.of(WalletPlace.Upstream).database.exists())
    }

    @Test
    fun `under the home profile the file is upstream's`() {
        assertEquals(
            app.getDatabasePath(DatabaseService.DATABASE_NAME),
            contextOf(WalletPlace.Upstream).getDatabasePath(DatabaseService.DATABASE_NAME),
        )
    }

    @Test
    fun `when upstream deletes its database, every profile's goes, and no other`() {
        val wallets = listOf(folder.of(dev), folder.of(WalletPlace.Upstream)).map { it.database }
        val other = app.getDatabasePath("androidx.work.workdb")
        checkNotNull(other.parentFile).mkdirs()
        (wallets + other).forEach { it.writeText("") }

        assertTrue(contextOf(dev).deleteDatabase(DatabaseService.DATABASE_NAME))

        assertTrue(wallets.none { it.exists() })
        assertTrue(other.exists())
    }

    @Test
    fun `another database keeps its own name`() {
        val name = "androidx.work.workdb"
        val file = app.getDatabasePath(name)
        checkNotNull(file.parentFile).mkdirs()
        file.writeText("")

        assertEquals(file, contextOf(dev).getDatabasePath(name))
        assertTrue(contextOf(dev).deleteDatabase(name))
        assertFalse(file.exists())
    }
}
