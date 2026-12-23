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

import gr.grnet.eudiwallet.knowndata.interactor.KnownDataInteractor
import gr.grnet.eudiwallet.knowndata.interactor.KnownPartiesPartialState
import gr.grnet.eudiwallet.knowndata.interactor.KnownPartyPartialState
import gr.grnet.eudiwallet.knowndata.model.KnownClaimUi
import gr.grnet.eudiwallet.knowndata.model.KnownDocumentUi
import gr.grnet.eudiwallet.knowndata.model.KnownPartyRowUi
import gr.grnet.eudiwallet.knowndata.model.KnownPartyUi
import gr.grnet.eudiwallet.knowndata.model.SharingUi
import kotlinx.coroutines.CompletableDeferred

/** The screens' interactor for their tests: returns [parties] and [party], and records what was asked. */
class FakeKnownDataInteractor(
    var parties: KnownPartiesPartialState = KnownPartiesPartialState.Success(listOf(SHOP_ROW)),
    var party: KnownPartyPartialState = KnownPartyPartialState.Success(SHOP),
) : KnownDataInteractor {
    /** Holds a read of the list until the test completes it. */
    var readGate: CompletableDeferred<Unit>? = null
    var reads = 0
        private set
    val asked = mutableListOf<Set<String>>()

    override suspend fun getParties(): KnownPartiesPartialState {
        reads++
        readGate?.await()
        return parties
    }

    override suspend fun getParty(sharingIds: Set<String>): KnownPartyPartialState {
        asked += sharingIds
        return party
    }

    companion object {
        val SHOP_ROW = KnownPartyRowUi(sharingId = "two", name = "Shop", summary = "Shared twice", warning = null)

        val SHOP = KnownPartyUi(
            name = "Shop",
            identity = null,
            isDoubtful = false,
            recognition = "Possibly, for a reason",
            documents = listOf(KnownDocumentUi("My ID", listOf(KnownClaimUi("Given name", "12 Dec 2026")))),
            purposes = listOf("Age check"),
            sharings = listOf(SharingUi(id = "two", time = "today"), SharingUi(id = "one", time = "yesterday")),
        )
    }
}
