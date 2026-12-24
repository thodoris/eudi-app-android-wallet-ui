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
import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.storagelogic.service.DatabaseService
import gr.grnet.eudiwallet.profile.WalletPlace
import java.io.File

/** The files of one profile's wallet. */
data class WalletFiles(
    /** wallet-core's documents and the records of their keys. */
    val documents: File,
    /** wallet-core's issuance records, with the tokens that renew a document. */
    val issuance: File,
    /** Upstream's database: the history, the bookmarks and what the app knows of each document. */
    val database: File,
)

/**
 * The wallets on this phone. A wallet's files have upstream's names and folders, with a prefix
 * unless it is the home profile's. The names are wallet-core's and upstream's defaults.
 */
class WalletFolder(private val context: Context) {
    fun of(place: WalletPlace): WalletFiles = files(prefix(place))

    /**
     * Every wallet with a file on the phone, those of profiles this build does not have included.
     * A folder that cannot be read fails: a wallet must not be missed.
     */
    fun all(): List<WalletFiles> {
        val upstream = of(WalletPlace.Upstream)
        return listOf(upstream.documents, upstream.issuance, upstream.database)
            .flatMap { file -> prefixesOf(file) }
            .distinct()
            .map(::files)
    }

    private fun prefixesOf(upstreamFile: File): List<String> {
        val folder = checkNotNull(upstreamFile.parentFile) { "$upstreamFile has no folder" }
        if (!folder.exists()) return emptyList()
        return checkNotNull(folder.list()) { "$folder cannot be read" }
            .filter { it.endsWith(upstreamFile.name) }
            .map { it.removeSuffix(upstreamFile.name) }
            .filter { it.isEmpty() || OWN_PREFIX.matches(it) }
    }

    private fun prefix(place: WalletPlace): String = when (place) {
        WalletPlace.Upstream -> ""
        is WalletPlace.Own -> "grnetlab-${place.id.value}."
    }

    private fun files(prefix: String) = WalletFiles(
        documents = File(context.noBackupFilesDir, prefix + DOCUMENTS),
        issuance = File(context.noBackupFilesDir, prefix + ISSUANCE),
        database = context.getDatabasePath(prefix + DatabaseService.DATABASE_NAME),
    )

    companion object {
        /** wallet-core 2.0.0: EudiWallet.Builder.defaultStoragePath. */
        const val DOCUMENTS = "${EudiWalletConfig.DEFAULT_DOCUMENT_MANAGER_IDENTIFIER}.db"

        /** wallet-core 2.0.0: EudiWallet.Builder.build, where the configuration names no storage. */
        const val ISSUANCE = "issuance_metadata.db"

        /** A profile's id has lowercase words and hyphens only (ProfileCatalog), so never a dot. */
        private val OWN_PREFIX = Regex("grnetlab-[a-z0-9-]+\\.")
    }
}
