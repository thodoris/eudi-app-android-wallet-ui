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

import gr.grnet.eudiwallet.profile.ProfileId

/**
 * A script for showing the wallet to others: what must be ready ([profile], [documents]), then the
 * [steps]. It is data only, so a new demo is one more of these, in the module it belongs to, and one
 * line in the app's wiring. [shows]: what the audience learns, in a sentence.
 */
data class Demo(
    /** Its part of the route to its screen. */
    val id: String,
    val title: LocalText,
    val shows: LocalText,
    val profile: ProfileId,
    val documents: List<DemoDocument>,
    val steps: List<DemoStep>,
) {
    init {
        require(ID.matches(id)) { "A demo's id is lowercase words with hyphens, not: [$id]" }
        require(steps.isNotEmpty()) { "The demo $id has no steps" }
    }

    private companion object {
        val ID = Regex("[a-z0-9]+(-[a-z0-9]+)*")
    }
}

/** A document the demo needs, and [howToAdd] it. */
data class DemoDocument(
    /** An mdoc's docType or an SD-JWT VC's vct. */
    val type: String,
    /**
     * The details the steps ask for, by their names in the document. An issuer can leave out one that
     * is optional, and a wallet refuses a request for a detail its document lacks.
     */
    val details: Set<String>,
    val name: LocalText,
    val howToAdd: LocalText,
)

/** One step: what the presenter does, what the audience should [notice] then, and the button for it. */
data class DemoStep(val text: LocalText, val notice: LocalText? = null, val action: DemoAction? = null)

/** What a step's button does. */
sealed interface DemoAction {
    data class OpenPage(val address: String) : DemoAction {
        init {
            require(address.startsWith("https://")) { "A demo's page is at an https address, not: [$address]" }
        }
    }

    data class OpenScreen(val screen: WalletScreen) : DemoAction
}

/** Our screens that a demo may lead to. The app's wiring knows their routes. */
enum class WalletScreen { LATEST_EXPLANATION, WHAT_THEY_KNOW }

/** The demos of this build, in the order the menu shows them. */
class DemoCatalog(val demos: List<Demo>) {
    init {
        val ids = demos.map { it.id }
        require(ids.distinct() == ids) { "Two demos have the same id: $ids" }
    }

    fun find(id: String): Demo? = demos.find { it.id == id }
}
