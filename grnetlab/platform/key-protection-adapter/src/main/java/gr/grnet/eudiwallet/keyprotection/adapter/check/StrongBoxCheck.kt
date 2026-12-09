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

package gr.grnet.eudiwallet.keyprotection.adapter.check

import gr.grnet.eudiwallet.keyprotection.AttemptDecision
import gr.grnet.eudiwallet.keyprotection.KeyProtectionState
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckResult
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckRun
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckRun.Companion.describe
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The StrongBox check of this process: a control key in the TEE, then the same key in
 * StrongBox. The start gate starts it; the configuration reads [state].
 */
interface StrongBoxCheck {
    /** What the rule reads: this process's result once its check has finished, else the stored one. */
    val state: KeyProtectionState

    /**
     * Starts the check if this OS build needs one, or with [again] ("Check again"); the decision
     * and the saved attempt happen in the check's own scope as well. While a check runs, every
     * call returns its job.
     */
    fun start(again: Boolean = false): Job
}

/**
 * Runs in [scope] (app-wide, never cancelled: a keystore call blocks its thread).
 * [strongBoxDeclared] is read when this is made, from the phone's features, without multipaz:
 * wallet-core reads its configuration before it initialises multipaz.
 */
class StrongBoxCheckImpl(
    private val store: StrongBoxCheckStore,
    private val strongBoxDeclared: Boolean,
    private val makeProbe: suspend () -> KeyProbe,
    private val log: (String) -> Unit,
    private val scope: CoroutineScope,
) : StrongBoxCheck {
    private val lock = Any()
    private var running: Job? = null

    @Volatile
    private var finished: StrongBoxCheckResult? = null

    override val state: KeyProtectionState
        get() = KeyProtectionState(strongBoxDeclared, finished ?: store.latestResult())

    override fun start(again: Boolean): Job = synchronized(lock) {
        running?.takeIf { it.isActive } ?: scope.launch { attempt(again) }.also { running = it }
    }

    private suspend fun attempt(again: Boolean) {
        val decision = runCatching { store.beginAttempt(strongBoxDeclared, again) }.getOrElse {
            log("${StrongBoxCheckRun.PREFIX} not started: its attempt was not saved: ${describe(it)}")
            return
        }
        when (decision) {
            AttemptDecision.START -> finish(runSteps())
            AttemptDecision.GAVE_UP ->
                log(StrongBoxCheckRun.gaveUpLine(runCatching { store.latestResult() }.getOrNull()))
            AttemptDecision.NOT_NEEDED -> Unit
        }
    }

    private suspend fun runSteps(): StrongBoxCheckRun = runCatching { makeProbe() }.fold(
        onSuccess = { probe ->
            probe.probe(strongBox = false)?.let { StrongBoxCheckRun.ControlFailed(it) }
                ?: probe.probe(strongBox = true)?.let { StrongBoxCheckRun.StrongBoxFailed(it) }
                ?: StrongBoxCheckRun.BothWorked
        },
        onFailure = { error ->
            if (error is CancellationException) throw error
            StrongBoxCheckRun.NotStarted(error)
        },
    )

    /** An inconclusive run keeps an earlier PASSED or FAILED, in the record and in this process. */
    private fun finish(run: StrongBoxCheckRun) {
        log(run.logLine())
        val applies = runCatching { store.finish(run.result) }.getOrElse {
            log("${StrongBoxCheckRun.PREFIX} result not saved; it applies in this process only: ${describe(it)}")
            StrongBoxCheckStore.resultAfter(runCatching { store.latestResult() }.getOrNull(), run.result)
        }
        if (applies != run.result) log(StrongBoxCheckRun.keptLine(applies))
        finished = applies
    }
}
