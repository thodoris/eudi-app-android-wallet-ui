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

package gr.grnet.eudiwallet.setup.interactor

import androidx.annotation.StringRes
import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.servercheck.Misfit
import gr.grnet.eudiwallet.servercheck.ServerAnswer
import gr.grnet.eudiwallet.servercheck.Verdict
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.profiles.model.ServerMark
import gr.grnet.eudiwallet.setup.ui.profiles.model.ServerUi

/** The answer in words, never "ready": the check stops before the sign-in. */
internal fun ServerAnswer.toUi(texts: ResourceProvider): ServerUi {
    val said = verdict
    val shown = address.removePrefix("https://")
    return ServerUi(
        name = if (isWalletProvider) texts.getString(R.string.grnetlab_check_wallet_provider, shown) else shown,
        mark = said.mark,
        answer = when (said) {
            Verdict.Asking -> texts.getString(R.string.grnetlab_check_asking)
            Verdict.Fits -> texts.getString(R.string.grnetlab_check_fits)
            Verdict.Answers -> texts.getString(R.string.grnetlab_check_answers)
            Verdict.NoAnswer -> texts.getString(R.string.grnetlab_check_no_answer)
            is Verdict.DoesNotFit ->
                texts.getString(R.string.grnetlab_check_does_not_fit, texts.getString(said.reason.text)) +
                    " " + texts.getString(said.reason.consequence)
            is Verdict.CouldNotTell -> texts.getString(
                R.string.grnetlab_check_could_not_tell,
                said.reason?.let { "${texts.getString(it.text)} (${said.detail})" } ?: said.detail,
            )
        },
    )
}

private val Verdict.mark: ServerMark
    get() = when (this) {
        Verdict.Asking -> ServerMark.ASKING
        Verdict.Fits, Verdict.Answers -> ServerMark.GOOD
        Verdict.NoAnswer, is Verdict.CouldNotTell -> ServerMark.UNKNOWN
        is Verdict.DoesNotFit -> ServerMark.BAD
    }

@get:StringRes
private val Misfit.text: Int
    get() = when (this) {
        Misfit.TRUST -> R.string.grnetlab_check_reason_trust
        Misfit.PLAIN_ANSWERS -> R.string.grnetlab_check_reason_plain_answers
        Misfit.NO_PUSHED_REQUESTS -> R.string.grnetlab_check_reason_pushed_requests
        Misfit.NO_WALLET_ATTESTATION -> R.string.grnetlab_check_reason_wallet_attestation
        Misfit.REGISTRATION -> R.string.grnetlab_check_reason_registration
    }

/** A registration certificate is for some documents, and only one was tried. */
@get:StringRes
private val Misfit.consequence: Int
    get() = when (this) {
        Misfit.REGISTRATION -> R.string.grnetlab_check_a_document_may_stop
        else -> R.string.grnetlab_check_documents_stop
    }
