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

import gr.grnet.eudiwallet.knowndata.interactor.ExplanationInteractor
import gr.grnet.eudiwallet.knowndata.interactor.ExplanationPartialState
import gr.grnet.eudiwallet.knowndata.interactor.RequestsPartialState
import gr.grnet.eudiwallet.knowndata.model.ExplanationSectionUi
import gr.grnet.eudiwallet.knowndata.model.ExplanationUi
import gr.grnet.eudiwallet.knowndata.model.RequestRowUi

/** The explanation screens' interactor for their tests; [asked] has each request asked for, null for the newest. */
class FakeExplanationInteractor(
    var requests: RequestsPartialState = RequestsPartialState.Success(listOf(SHOP_REQUEST)),
    var explanation: ExplanationPartialState = ExplanationPartialState.Success(SHOP_EXPLANATION),
) : ExplanationInteractor {
    val asked = mutableListOf<String?>()

    override suspend fun getRequests(): RequestsPartialState = requests

    override suspend fun explain(requestId: String?): ExplanationPartialState {
        asked += requestId
        return explanation
    }

    companion object {
        val SHOP_REQUEST = RequestRowUi(requestId = "two", name = "Shop", summary = "Today: data sent", warning = null)

        val SHOP_EXPLANATION = ExplanationUi(
            requestId = "two",
            name = "Shop",
            outcome = "It asked and you sent",
            sections = listOf(
                ExplanationSectionUi(title = "Sent", items = listOf("My ID: Given name"), text = "And no more"),
                ExplanationSectionUi(title = "Asked by", text = "Nobody knows", isWarning = true),
            ),
        )
    }
}
