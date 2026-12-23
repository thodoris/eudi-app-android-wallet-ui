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

package gr.grnet.eudiwallet.profile

/** Where on the phone a profile's wallet is: its documents, issuance records and history. */
sealed interface WalletPlace {
    /** Upstream's own files: the wallet of the home profile (ProfileStorage.readHome). */
    data object Upstream : WalletPlace

    /** Files of its own, named after the profile. */
    data class Own(val id: ProfileId) : WalletPlace
}
