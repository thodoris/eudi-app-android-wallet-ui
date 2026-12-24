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

package gr.grnet.eudiwallet.demos

import gr.grnet.eudiwallet.demos.interactor.DemoPartialState
import gr.grnet.eudiwallet.demos.interactor.DemosInteractor
import gr.grnet.eudiwallet.demos.model.DemoButtonUi
import gr.grnet.eudiwallet.demos.model.DemoRowUi
import gr.grnet.eudiwallet.demos.model.DemoStepUi
import gr.grnet.eudiwallet.demos.model.DemoTarget
import gr.grnet.eudiwallet.demos.model.DemoUi
import gr.grnet.eudiwallet.demos.model.PreparationUi

/** The demos' interactor for the screens' tests. */
class FakeDemosInteractor(
    var rows: List<DemoRowUi> = listOf(CARD_ROW),
    var demo: DemoPartialState = DemoPartialState.Success(CARD_DEMO),
) : DemosInteractor {
    override fun getDemos(): List<DemoRowUi> = rows

    override suspend fun getDemo(id: String): DemoPartialState = demo

    override fun pageNotOpened(address: String): String = "Cannot open $address"

    companion object {
        val CARD_ROW = DemoRowUi(id = "card", title = "Show a card", shows = "That a card is enough")

        val CARD_DEMO = DemoUi(
            title = "Show a card",
            shows = "That a card is enough",
            preparations = listOf(
                PreparationUi(name = "The profile", status = "Done", isReady = true),
                PreparationUi(
                    name = "A card",
                    status = "Missing",
                    isReady = false,
                    help = "Ask for one",
                    button = DemoButtonUi("Add it", DemoTarget.Screen("ADD")),
                ),
            ),
            steps = listOf(
                DemoStepUi(
                    text = "1. Ask",
                    notice = null,
                    button = DemoButtonUi("Open it", DemoTarget.Page("https://example.org")),
                ),
                DemoStepUi(text = "2. Share", notice = "Only the card", button = null),
            ),
        )
    }
}
