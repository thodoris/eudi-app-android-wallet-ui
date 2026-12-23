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

import android.content.Context
import android.content.ContextWrapper
import eu.europa.ec.storagelogic.service.DatabaseService
import gr.grnet.eudiwallet.profile.WalletPlace
import java.io.File

/**
 * The context upstream's provideAppDatabase opens its database with: Room and SQLCipher ask it
 * for the file, so it gives [open]'s. Upstream deletes the database only when the key of the
 * database is lost; all profiles share that key, so every profile's database goes then.
 */
class ProfileDatabaseContext(
    base: Context,
    private val folder: WalletFolder,
    private val open: WalletPlace,
) : ContextWrapper(base) {
    override fun getDatabasePath(name: String): File =
        if (name == DatabaseService.DATABASE_NAME) folder.of(open).database else super.getDatabasePath(name)

    override fun deleteDatabase(name: String): Boolean =
        if (name == DatabaseService.DATABASE_NAME) {
            folder.all().map { baseContext.deleteDatabase(it.database.name) }.any { it }
        } else {
            super.deleteDatabase(name)
        }
}
