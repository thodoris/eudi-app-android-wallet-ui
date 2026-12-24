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

package gr.grnet.eudiwallet.knowndata

import java.time.LocalDateTime

/** One time this wallet shared data, as its history records it: which data, never the values. */
data class Sharing(
    val id: String,
    val time: LocalDateTime,
    val party: Party,
    /** Why the party asked, as its registration says. */
    val purpose: String?,
    val claims: Set<SharedClaim>,
) {
    /** Whether this sharing alone lets the party recognise the user again. */
    val recognition: Recognition = if (claims.identifyOnePerson()) Recognition.YES else Recognition.POSSIBLY
}

/** Who received the data. */
data class Party(
    val name: String?,
    val registeredId: RegisteredId?,
    val identity: Identity,
)

/** What the wallet could tell about who the party was when it shared the data. */
enum class Identity {
    /** Its registration was verified: the name and the identifier are its own. */
    REGISTERED,

    /** The name is the one in the certificate it asked with, which the wallet trusted. */
    CERTIFICATE,

    /** The name and the identifier may be another party's, or there is no name at all. */
    UNVERIFIED,
}

/** An identifier in a register, such as a VAT number. */
data class RegisteredId(val scheme: String, val value: String)

/**
 * One piece of data of a document: the document's type and the names that lead to it. Without
 * names it is the document itself, shown with no other data.
 */
data class SharedClaim(val documentType: String, val path: List<String>)
