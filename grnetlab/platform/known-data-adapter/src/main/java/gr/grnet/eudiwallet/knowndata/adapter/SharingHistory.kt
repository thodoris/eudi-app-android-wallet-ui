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

package gr.grnet.eudiwallet.knowndata.adapter

import eu.europa.ec.corelogic.controller.WalletCoreTransactionLogController
import eu.europa.ec.corelogic.model.ClaimPathSegment
import eu.europa.ec.corelogic.model.ClaimRefDomain
import eu.europa.ec.corelogic.model.CredentialClaimsDomain
import eu.europa.ec.corelogic.model.InteractingPartyDomain
import eu.europa.ec.corelogic.model.RecordedRegistrationCheckDomain
import eu.europa.ec.corelogic.model.TransactionLogDomain
import gr.grnet.eudiwallet.knowndata.Identity
import gr.grnet.eudiwallet.knowndata.Party
import gr.grnet.eudiwallet.knowndata.RegisteredId
import gr.grnet.eudiwallet.knowndata.SharedClaim
import gr.grnet.eudiwallet.knowndata.Sharing

/** Every time the open wallet shared data. */
interface SharingHistory {
    suspend fun read(): List<Sharing>
}

/**
 * Upstream's history, which the open profile's wallet keeps. A presentation that failed may have
 * shared data all the same (upstream's note on `canRequestDataDeletion`), so what was presented
 * counts, not the result.
 */
class SharingHistoryImpl(
    private val transactionLog: WalletCoreTransactionLogController,
) : SharingHistory {
    override suspend fun read(): List<Sharing> =
        transactionLog.getTransactionLogs()
            .filterIsInstance<TransactionLogDomain.Presentation>()
            .map { it.toSharing() }
            .filter { it.claims.isNotEmpty() }
}

private fun TransactionLogDomain.Presentation.toSharing() = Sharing(
    id = id,
    time = time,
    party = party.toParty(identity()),
    purpose = registration?.purpose?.takeIf { it.isNotBlank() },
    claims = claimsPresented.flatMap { it.toSharedClaims() }.toSet(),
)

/**
 * Without anything taken from a registration certificate, wallet-core records the name in the
 * certificate the party signed its request with, and only if it trusted that one. This is the
 * usual case: upstream's setting that checks registrations is off by default.
 */
private fun TransactionLogDomain.Presentation.identity(): Identity = when {
    registrationCheck == RecordedRegistrationCheckDomain.Verified -> Identity.REGISTERED
    hasUnverifiedRegistration || party.recordedName() == null -> Identity.UNVERIFIED
    else -> Identity.CERTIFICATE
}

private fun InteractingPartyDomain.toParty(identity: Identity) = Party(
    name = recordedName(),
    registeredId = identifier?.let { RegisteredId(scheme = it.schemeUri, value = it.value) },
    identity = identity,
)

private fun InteractingPartyDomain.recordedName(): String? =
    name?.text?.trim()?.takeIf { it.isNotEmpty() && it != NO_NAME }

/** A document shown without any data that is optional has no claims, and was shared all the same. */
private fun CredentialClaimsDomain.toSharedClaims(): List<SharedClaim> =
    claims.map { it.names() }.ifEmpty { listOf(emptyList<String>()) }
        .map { SharedClaim(documentType = credential.identifier, path = it) }

/**
 * The names on the claim's path, without an mdoc's namespace, the only first name with a dot in
 * it, and without a position in a list ("nationalities" for the first one). wallet-core gives a
 * position in an SD-JWT VC as a name too; the age in "age_equal_or_over" is none.
 */
private fun ClaimRefDomain.names(): List<String> {
    val names = segments.filterIsInstance<ClaimPathSegment.Key>().map { it.name }
    val path = if (names.size > 1 && '.' in names.first()) names.drop(1) else names
    return path.filterIndexed { index, name ->
        index == 0 || !POSITION.matches(name) || path[index - 1] == AGE_LIMITS
    }
}

private val POSITION = Regex("""\d+|null""")
private const val AGE_LIMITS = "age_equal_or_over"

/** What wallet-core 1.0.0 records as the name of a party that gave none (`PresentationLogBuilder`). */
internal const val NO_NAME = "Unidentified Relying Party"
