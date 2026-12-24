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

/** What became of a request, as far as the history shows. */
enum class Outcome {
    /** The answer left the wallet, with the data in [DataRequest.sent]. */
    SENT,

    /**
     * There was an answer with data, and the history does not show that it was completed: an error,
     * or it stopped. The party may have received it.
     */
    POSSIBLY_RECEIVED,

    /**
     * The history has no data sent: the user refused, the wallet did not have the data or blocked
     * the request, or it stopped.
     */
    NOTHING_SENT,

    /** An answer left the wallet, and the history does not say what it held. */
    NOT_RECORDED,
}

/** One time a party asked this wallet for data, as its history records it: never the values. */
data class DataRequest(
    val id: String,
    val time: LocalDateTime,
    val party: Party,
    /** Why the party asked, as its registration says. */
    val purpose: String?,
    /**
     * The data asked for that the wallet had, also when it would not send it. The history does not
     * have the rest of the request.
     */
    val offered: Set<SharedClaim>,
    /** The data in the wallet's answer, as far as the history shows. */
    val sent: Set<SharedClaim>,
    /** Whether the history shows that the answer left the wallet. */
    val isCompleted: Boolean,
    /** Whether the request also held something to approve, such as a signature. */
    val asksApproval: Boolean,
) {
    val outcome: Outcome = when {
        sent.isEmpty() -> if (isCompleted) Outcome.NOT_RECORDED else Outcome.NOTHING_SENT
        isCompleted -> Outcome.SENT
        else -> Outcome.POSSIBLY_RECEIVED
    }

    /**
     * The data offered that no document sent. The history can name another type for a document
     * offered than for the same one sent, so the type does not count: better to leave a second
     * document out than to say that data was not sent when it was.
     */
    val notSent: Set<SharedClaim> = offered.filterNot { claim -> sent.any { it.covers(claim) } }.toSet()

    /** This request as a sharing; null when the history has no data sent. */
    val sharing: Sharing? =
        if (sent.isEmpty()) null else Sharing(id = id, time = time, party = party, purpose = purpose, claims = sent)
}

/** The same data, a part of it, or the whole it is a part of. A document itself was sent with any of its data. */
private fun SharedClaim.covers(offered: SharedClaim): Boolean = when {
    offered.path.isEmpty() -> true
    path.isEmpty() -> false
    else -> path.zip(offered.path).all { (one, other) -> one == other }
}
