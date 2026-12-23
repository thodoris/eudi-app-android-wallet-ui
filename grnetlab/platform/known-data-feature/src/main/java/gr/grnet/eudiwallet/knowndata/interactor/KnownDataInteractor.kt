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

package gr.grnet.eudiwallet.knowndata.interactor

import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.knowndata.Identity
import gr.grnet.eudiwallet.knowndata.KnownParty
import gr.grnet.eudiwallet.knowndata.R
import gr.grnet.eudiwallet.knowndata.Recognition
import gr.grnet.eudiwallet.knowndata.adapter.SharingHistory
import gr.grnet.eudiwallet.knowndata.byParty
import gr.grnet.eudiwallet.knowndata.model.KnownClaimUi
import gr.grnet.eudiwallet.knowndata.model.KnownDocumentUi
import gr.grnet.eudiwallet.knowndata.model.KnownPartyRowUi
import gr.grnet.eudiwallet.knowndata.model.KnownPartyUi
import gr.grnet.eudiwallet.knowndata.model.SharingUi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

sealed interface KnownPartiesPartialState {
    data class Success(val parties: List<KnownPartyRowUi>) : KnownPartiesPartialState
    data class Failure(val error: String) : KnownPartiesPartialState
}

sealed interface KnownPartyPartialState {
    data class Success(val party: KnownPartyUi) : KnownPartyPartialState

    /** The history has none of the sharings asked for any more: the user deleted them. */
    data object Gone : KnownPartyPartialState
    data class Failure(val error: String) : KnownPartyPartialState
}

/** What the screens "What they know about me" show. */
interface KnownDataInteractor {
    suspend fun getParties(): KnownPartiesPartialState

    /** The party that received any of [sharingIds]. */
    suspend fun getParty(sharingIds: Set<String>): KnownPartyPartialState
}

/** Computed from the [history] at each call (grnetlab/docs/adr/0013-*). */
class KnownDataInteractorImpl(
    private val history: SharingHistory,
    private val resourceProvider: ResourceProvider,
    private val logController: LogController,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : KnownDataInteractor {
    private val names = KnownDataNames(resourceProvider)

    override suspend fun getParties(): KnownPartiesPartialState = withContext(dispatcher) {
        runCatching { history.read().byParty().map { it.toRow() } }.fold(
            onSuccess = { KnownPartiesPartialState.Success(it) },
            onFailure = { KnownPartiesPartialState.Failure(it.toMessage()) },
        )
    }

    override suspend fun getParty(sharingIds: Set<String>): KnownPartyPartialState = withContext(dispatcher) {
        runCatching {
            history.read().byParty().find { party -> party.sharings.any { it.id in sharingIds } }?.toUi()
        }.fold(
            onSuccess = { party -> party?.let { KnownPartyPartialState.Success(it) } ?: KnownPartyPartialState.Gone },
            onFailure = { KnownPartyPartialState.Failure(it.toMessage()) },
        )
    }

    private fun Throwable.toMessage(): String {
        if (this is CancellationException) throw this
        logController.e { "grnetlab: the history could not be read: ${stackTraceToString()}" }
        return "${resourceProvider.genericErrorMessage()} (${this::class.simpleName}: $message)"
    }

    private fun KnownParty.toRow() = KnownPartyRowUi(
        sharingId = sharings.first().id,
        name = shownName(),
        summary = resourceProvider.getQuantityString(
            R.plurals.grnetlab_known_data_times,
            sharings.size,
            sharings.size,
            date().format(sharings.first().time),
        ),
        warning = if (identity == Identity.UNVERIFIED && name != null) {
            resourceProvider.getString(R.string.grnetlab_known_data_not_verified)
        } else {
            null
        },
    )

    private fun KnownParty.toUi() = KnownPartyUi(
        name = shownName(),
        identity = when (identity) {
            Identity.REGISTERED -> null
            Identity.CERTIFICATE -> R.string.grnetlab_known_data_identity_certificate
            Identity.UNVERIFIED if name == null -> R.string.grnetlab_known_data_identity_unknown
            Identity.UNVERIFIED -> R.string.grnetlab_known_data_identity_unverified
        }?.let { resourceProvider.getString(it) },
        isDoubtful = identity == Identity.UNVERIFIED,
        recognition = resourceProvider.getString(
            when (recognition) {
                Recognition.YES -> R.string.grnetlab_known_data_recognition_yes
                Recognition.POSSIBLY -> R.string.grnetlab_known_data_recognition_possibly
            },
        ),
        documents = documents(),
        purposes = purposes,
        sharings = sharings.map { SharingUi(id = it.id, time = dateTime().format(it.time)) },
    )

    /**
     * By the names shown, not the identifiers: the PID names some data differently as mdoc and as
     * SD-JWT VC, and the user has one date of birth. The first of a name is its newest.
     */
    private fun KnownParty.documents(): List<KnownDocumentUi> =
        lastReceived.entries.groupBy { (claim, _) -> names.document(claim.documentType) }
            .map { (document, received) ->
                KnownDocumentUi(
                    name = document,
                    claims = received
                        .map { (claim, time) ->
                            KnownClaimUi(name = names.claim(claim.path), lastReceived = date().format(time))
                        }
                        .distinctBy { it.name },
                )
            }

    private fun KnownParty.shownName(): String =
        name ?: resourceProvider.getString(R.string.grnetlab_known_data_unknown)

    private fun date(): DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(resourceProvider.getLocale())

    private fun dateTime(): DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(resourceProvider.getLocale())
}
