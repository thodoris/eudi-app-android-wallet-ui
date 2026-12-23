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

import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager
import org.multipaz.storage.android.AndroidStorage

/**
 * wallet-core keeps the documents and issuance records of this configuration in [files]. It takes
 * the place of the issuance records only as part of issuance settings: [issuance], upstream's for
 * its issuers. wallet-core reads the rest of them only for an issuer without settings of its own,
 * and upstream gives each issuer its own (WalletCoreDocumentsController).
 */
fun EudiWalletConfig.keepWalletIn(files: WalletFiles, issuance: OpenId4VciManager.Config): EudiWalletConfig =
    configureDocumentManager(storagePath = files.documents.absolutePath)
        .configureOpenId4Vci(
            issuance.copy(issuanceMetadataStorage = AndroidStorage(files.issuance.absolutePath)),
        )
