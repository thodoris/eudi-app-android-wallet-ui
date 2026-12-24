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

package gr.grnet.eudiwallet.demos.model

/** One demo in the list. */
data class DemoRowUi(val id: String, val title: String, val shows: String)

/** One demo, in the language of the app. */
data class DemoUi(
    val title: String,
    val shows: String,
    /** What must be ready before the audience is there. */
    val preparations: List<PreparationUi>,
    val steps: List<DemoStepUi>,
)

/** Something that must be ready, as the wallet itself finds it. */
data class PreparationUi(
    val name: String,
    /** Whether it is ready, in words. */
    val status: String,
    val isReady: Boolean,
    /** How to get it ready; null when there is nothing to do, or not yet. */
    val help: String? = null,
    val button: DemoButtonUi? = null,
)

/** A step, numbered in [text]; [notice]: what the audience should notice then. */
data class DemoStepUi(val text: String, val notice: String?, val button: DemoButtonUi?)

data class DemoButtonUi(val label: String, val target: DemoTarget)

/** Where a button leads. */
sealed interface DemoTarget {
    data class Screen(val route: String) : DemoTarget
    data class Page(val address: String) : DemoTarget
}
