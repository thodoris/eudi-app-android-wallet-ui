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
import gr.grnet.eudiwallet.knowndata.DataRequest
import gr.grnet.eudiwallet.knowndata.Outcome
import gr.grnet.eudiwallet.knowndata.R
import gr.grnet.eudiwallet.knowndata.adapter.RequestHistory
import gr.grnet.eudiwallet.knowndata.model.ExplanationUi
import gr.grnet.eudiwallet.knowndata.model.RequestRowUi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface RequestsPartialState {
    data class Success(val requests: List<RequestRowUi>) : RequestsPartialState
    data class Failure(val error: String) : RequestsPartialState
}

sealed interface ExplanationPartialState {
    data class Success(val explanation: ExplanationUi) : ExplanationPartialState

    /** The history does not have the request, or has none at all. */
    data object NotFound : ExplanationPartialState
    data class Failure(val error: String) : ExplanationPartialState
}

/** What the screens "Explain what just happened" show. */
interface ExplanationInteractor {
    /** Newest first. */
    suspend fun getRequests(): RequestsPartialState

    /** The request with this id, or without one the newest. */
    suspend fun explain(requestId: String?): ExplanationPartialState
}

/** Read from the [history] at each call. No text says more than it proves (grnetlab/docs/adr/0015-*). */
class ExplanationInteractorImpl(
    private val history: RequestHistory,
    private val resourceProvider: ResourceProvider,
    logController: LogController,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ExplanationInteractor {
    private val texts = HistoryTexts(resourceProvider, logController)
    private val writer = ExplanationWriter(resourceProvider, texts)

    override suspend fun getRequests(): RequestsPartialState = withContext(dispatcher) {
        runCatching { history.read().sortedByDescending { it.time }.map { it.toRow() } }.fold(
            onSuccess = { RequestsPartialState.Success(it) },
            onFailure = { RequestsPartialState.Failure(texts.readFailure(it)) },
        )
    }

    override suspend fun explain(requestId: String?): ExplanationPartialState = withContext(dispatcher) {
        runCatching {
            val requests = history.read()
            when (requestId) {
                null -> requests.maxByOrNull { it.time }
                else -> requests.find { it.id == requestId }
            }?.let(writer::explain)
        }.fold(
            onSuccess = { it?.let(ExplanationPartialState::Success) ?: ExplanationPartialState.NotFound },
            onFailure = { ExplanationPartialState.Failure(texts.readFailure(it)) },
        )
    }

    private fun DataRequest.toRow() = RequestRowUi(
        requestId = id,
        name = texts.party(party.name),
        summary = resourceProvider.getString(
            when (outcome) {
                Outcome.SENT -> R.string.grnetlab_explain_row_sent
                Outcome.POSSIBLY_RECEIVED -> R.string.grnetlab_explain_row_possibly
                Outcome.NOTHING_SENT -> R.string.grnetlab_explain_row_nothing
                Outcome.NOT_RECORDED -> R.string.grnetlab_explain_row_incomplete
            },
            texts.dateTime(time),
        ),
        warning = texts.warning(party),
    )
}
