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

import androidx.annotation.StringRes
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.knowndata.DataRequest
import gr.grnet.eudiwallet.knowndata.Identity
import gr.grnet.eudiwallet.knowndata.Outcome
import gr.grnet.eudiwallet.knowndata.R
import gr.grnet.eudiwallet.knowndata.SharedClaim
import gr.grnet.eudiwallet.knowndata.model.ExplanationSectionUi
import gr.grnet.eudiwallet.knowndata.model.ExplanationUi

/** Puts a request for data into plain words. No text says more than the history proves (grnetlab/docs/adr/0015-*). */
internal class ExplanationWriter(
    private val resources: ResourceProvider,
    private val texts: HistoryTexts,
) {
    fun explain(request: DataRequest): ExplanationUi = request.toUi()

    private fun DataRequest.toUi() = ExplanationUi(
        requestId = id,
        name = texts.party(party.name),
        outcome = resources.getString(
            when (outcome) {
                Outcome.SENT -> R.string.grnetlab_explain_outcome_sent
                Outcome.POSSIBLY_RECEIVED -> R.string.grnetlab_explain_outcome_possibly
                Outcome.NOTHING_SENT -> R.string.grnetlab_explain_outcome_nothing
                Outcome.NOT_RECORDED -> R.string.grnetlab_explain_outcome_incomplete
            },
            texts.dateTime(time),
        ),
        sections = listOfNotNull(
            whoAsked(),
            purpose?.let { section(R.string.grnetlab_known_data_purposes, items = listOf(it)) },
            whatWasSent(),
            whatWasNotSent(),
            approval(),
            recognition(),
            sharing?.let { section(R.string.grnetlab_explain_can, R.string.grnetlab_explain_can_text) },
            section(R.string.grnetlab_explain_cannot, R.string.grnetlab_explain_cannot_text),
        ),
    )

    private fun DataRequest.whoAsked() = section(
        title = R.string.grnetlab_explain_who,
        text = when (party.identity) {
            Identity.REGISTERED -> R.string.grnetlab_explain_who_registered
            Identity.CERTIFICATE -> R.string.grnetlab_known_data_identity_certificate
            Identity.UNVERIFIED if party.name == null -> R.string.grnetlab_explain_who_unknown
            Identity.UNVERIFIED -> R.string.grnetlab_known_data_identity_unverified
        },
        isWarning = party.identity == Identity.UNVERIFIED,
    )

    private fun DataRequest.whatWasSent(): ExplanationSectionUi? = if (sent.isEmpty()) {
        null
    } else {
        section(
            title = if (outcome == Outcome.SENT) {
                R.string.grnetlab_explain_sent
            } else {
                R.string.grnetlab_explain_possibly_received
            },
            text = R.string.grnetlab_explain_sent_all,
            items = sent.byDocument(),
        )
    }

    /**
     * By the names shown, as the PID names some data differently as mdoc and as SD-JWT VC: what was
     * sent under one of them is not listed under the other. An answer the history does not know is
     * not judged.
     */
    private fun DataRequest.whatWasNotSent(): ExplanationSectionUi? {
        val sentNames = sent.map { texts.names.claim(it.path) }
        val items = notSent.filterNot { texts.names.claim(it.path) in sentNames }.toSet().byDocument()
        val text = when (outcome) {
            Outcome.NOT_RECORDED -> null
            Outcome.NOTHING_SENT if items.isEmpty() -> R.string.grnetlab_explain_not_sent_none
            Outcome.NOTHING_SENT -> R.string.grnetlab_explain_not_sent_any
            else -> R.string.grnetlab_explain_not_sent_rest.takeIf { items.isNotEmpty() }
        }
        return text?.let { section(R.string.grnetlab_explain_not_sent, text = it, items = items) }
    }

    private fun DataRequest.approval(): ExplanationSectionUi? = if (asksApproval) {
        section(R.string.grnetlab_explain_approval, R.string.grnetlab_explain_approval_text)
    } else {
        null
    }

    private fun DataRequest.recognition(): ExplanationSectionUi? = sharing?.let {
        ExplanationSectionUi(
            title = string(R.string.grnetlab_known_data_recognition),
            text = texts.recognition(it.recognition),
        )
    }

    /** One line for each document, with its data: "Driving licence: Family name, Photo". */
    private fun Set<SharedClaim>.byDocument(): List<String> =
        groupBy({ texts.names.document(it.documentType) }, { texts.names.claim(it.path) })
            .map { (document, claims) -> "$document: ${claims.distinct().joinToString()}" }

    private fun section(
        @StringRes title: Int,
        @StringRes text: Int? = null,
        items: List<String> = emptyList(),
        isWarning: Boolean = false,
    ) = ExplanationSectionUi(title = string(title), items = items, text = text?.let(::string), isWarning = isWarning)

    private fun string(@StringRes id: Int): String = resources.getString(id)
}
