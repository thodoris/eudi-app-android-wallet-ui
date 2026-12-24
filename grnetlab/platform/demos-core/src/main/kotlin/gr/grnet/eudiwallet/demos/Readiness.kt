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

package gr.grnet.eudiwallet.demos

import gr.grnet.eudiwallet.profile.ProfileId

/** What the wallet has now: its open [profile], and the [documents] it can show. */
data class WalletNow(val profile: ProfileId, val documents: List<WalletDocument>)

/** A document in the wallet: its type and the names of the details it has, as in [DemoDocument]. */
data class WalletDocument(val type: String, val details: Set<String>)

/** What of a demo's preparations is done. */
data class Readiness(val isProfileOpen: Boolean, val documents: Map<DemoDocument, DocumentState>)

enum class DocumentState {
    READY,

    /** No document of the type has all the details. */
    MISSING,

    /** Another profile is open, whose documents say nothing about those of the demo's profile. */
    UNKNOWN,
}

fun Demo.readiness(now: WalletNow): Readiness {
    val isProfileOpen = now.profile == profile
    return Readiness(
        isProfileOpen = isProfileOpen,
        documents = documents.associateWith { document ->
            when {
                !isProfileOpen -> DocumentState.UNKNOWN
                now.documents.any { it.serves(document) } -> DocumentState.READY
                else -> DocumentState.MISSING
            }
        },
    )
}

private fun WalletDocument.serves(needed: DemoDocument): Boolean =
    type == needed.type && details.containsAll(needed.details)
