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

package gr.grnet.eudiwallet.upstream.profileswitch

import eu.europa.ec.businesslogic.controller.log.LogController
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration

/** Steps before a restart that never stop it: each has a time limit, and a step not done is logged. */
internal class BestEffort(private val logController: LogController) {
    /** [step] says whether it was done; what kept it from that goes to the log, as [problem]. */
    suspend fun run(problem: String, limit: Duration, step: suspend () -> Boolean) {
        val done = runCatching { withTimeoutOrNull(limit) { step() } }
        if (done.getOrNull() != true) {
            logController.w { "grnetlab: before the restart, $problem: ${done.exceptionOrNull() ?: "the time was up"}" }
        }
    }
}
