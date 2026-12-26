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

package gr.grnet.eudiwallet.servercheck

import kotlinx.coroutines.flow.Flow

/** Asks the open profile's issuers and its wallet provider whether they answer and fit its settings. */
interface ServerCheck {
    /**
     * The profile's issuers in their order, then its wallet provider: first all [Verdict.Asking], then
     * again with each answer that comes. It asks when it is collected, and ends with the last answer.
     */
    fun run(): Flow<List<ServerAnswer>>
}

/** What became of asking the server at [address]. */
data class ServerAnswer(val address: String, val verdict: Verdict, val isWalletProvider: Boolean = false)

sealed interface Verdict {
    data object Asking : Verdict

    /** An issuer that answers and that the wallet, with this profile's settings, does not refuse. */
    data object Fits : Verdict

    /** A wallet provider that gave an attestation. */
    data object Answers : Verdict

    /** "Add document" would stop at this issuer. */
    data class DoesNotFit(val reason: Misfit) : Verdict

    /** No connection, or no answer in time. */
    data object NoAnswer : Verdict

    /** Neither yes nor no; [reason] when it may be that one, [detail] as the library words it. */
    data class CouldNotTell(val detail: String, val reason: Misfit? = null) : Verdict
}

/** Why the wallet refuses an issuer. */
enum class Misfit {
    /** Its signed data could not be confirmed with the profile's trust. */
    TRUST,

    /** It offers no encrypted answers, and the profile insists on them. */
    PLAIN_ANSWERS,

    /** Its server takes no pushed authorization requests, and the profile insists on them. */
    NO_PUSHED_REQUESTS,

    /** Its server does not take a wallet attestation as the wallet's proof of itself. */
    NO_WALLET_ATTESTATION,

    /** No registration certificate that covers the document, with the user's check of them on. */
    REGISTRATION,
}
