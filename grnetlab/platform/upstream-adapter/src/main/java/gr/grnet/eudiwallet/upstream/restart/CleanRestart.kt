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

package gr.grnet.eudiwallet.upstream.restart

import eu.europa.ec.businesslogic.controller.log.LogController
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The restart after a change that the whole app must see: another profile, another language.
 *
 * It first runs [stopBackgroundWork], upstream's own for its reset, which waits for a renewal of a
 * document that is running; cut off between the issuer's new token and its save, that document
 * would need a login again. At most [workWait]. The dashboard schedules the work again after the
 * unlock. If this fails or takes too long, the app restarts all the same.
 */
class CleanRestart(
    private val stopBackgroundWork: suspend () -> Boolean,
    private val restarter: AppRestarter,
    private val logController: LogController,
    private val workWait: Duration = 5.seconds,
) {
    private val bestEffort = BestEffort(logController)

    /**
     * [change] is what was changed, for the log. [lastSteps] run once the work has stopped, each in
     * [BestEffort.attempt]: one that throws outside it would stop the restart.
     */
    internal suspend fun run(change: String, lastSteps: suspend BestEffort.() -> Unit = {}) {
        bestEffort.attempt("the background work did not stop", workWait) { stopBackgroundWork() }
        bestEffort.lastSteps()
        logController.i { "grnetlab: $change; the app restarts" }
        restarter.restart()
    }

    /** Ends the process without starting the app again: the next start reads the disk. */
    fun end() = restarter.end()
}
