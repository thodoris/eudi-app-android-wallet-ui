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

package gr.grnet.eudiwallet.demos.adapter

import eu.europa.ec.corelogic.controller.WalletCoreDocumentsController
import eu.europa.ec.corelogic.extension.identifierString
import eu.europa.ec.corelogic.model.toDocumentIdentifier
import eu.europa.ec.eudi.wallet.document.IssuedDocument
import gr.grnet.eudiwallet.demos.WalletDocument
import gr.grnet.eudiwallet.demos.WalletNow
import gr.grnet.eudiwallet.profile.ActiveProfile

/** The wallet as a demo needs to know it. */
interface WalletState {
    suspend fun read(): WalletNow
}

/** [active]: the profile this process runs with, whose documents [documents] has. */
class WalletStateImpl(
    private val active: ActiveProfile,
    private val documents: WalletCoreDocumentsController,
) : WalletState {
    override suspend fun read() = WalletNow(
        profile = active.id,
        documents = documents.getAllIssuedDocuments()
            .filter { it.canBeShown() }
            .map { document ->
                WalletDocument(
                    type = document.toDocumentIdentifier().formatType,
                    details = document.data.claims.map { it.identifierString }.toSet(),
                )
            },
    )

    /** It has a credential that is valid now and not used up, and it is neither revoked nor suspended. */
    private suspend fun IssuedDocument.canBeShown(): Boolean =
        findCredential() != null && !documents.isDocumentRevoked(id)
}
