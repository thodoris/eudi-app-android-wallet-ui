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

import eu.europa.ec.authenticationlogic.controller.session.SessionController
import eu.europa.ec.authenticationlogic.controller.storage.PinStorageController
import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.corelogic.controller.ResetWalletPartialState
import eu.europa.ec.corelogic.controller.WalletCoreResetController
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.profile.ProfileStore
import gr.grnet.eudiwallet.profile.ProfileSwitchRule
import gr.grnet.eudiwallet.profile.SwitchCheck
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.cancellation.CancellationException

/** How a switch ended, as far as its caller sees it. */
sealed interface SwitchOutcome {
    /** The new profile is saved and the app restarts: this process ends. */
    data object Restarting : SwitchOutcome

    /**
     * Nothing was done. [closeEndsProcess]: a write failed earlier in this process, so its memory
     * may differ from the disk ([Failed.Stage]); leaving the step must end the process.
     */
    data class Refused(val reason: Reason, val closeEndsProcess: Boolean = false) : SwitchOutcome {
        enum class Reason {
            /** The switch rules refuse the target (ProfileSwitchRule). */
            NOT_ALLOWED,

            /** The wallet has a PIN and the session is locked. */
            LOCKED,

            /** A switch to another profile is running. */
            ALREADY_RUNNING,

            /** No switch was left unfinished. */
            NOTHING_PENDING,
        }
    }

    /**
     * A step failed; [stage] says where, and so what the wallet's state is. [canRetry] and
     * [closeEndsProcess] are the stage's, unless a write failed earlier in this process: then
     * no Retry, and leaving the step ends the process.
     */
    data class Failed(
        val stage: Stage,
        val message: String,
        val canRetry: Boolean = stage.canRetry,
        val closeEndsProcess: Boolean = stage.closeEndsProcess,
    ) : SwitchOutcome {
        /**
         * [canRetry]: running the switch again in this process can help. [closeEndsProcess]: the
         * disk holds what the next start needs (the mark, or the new profile), which this process
         * may not see the same way after a failed write (SharedPreferences changes its memory
         * before it writes): leaving the step must end the process, not start the wallet again.
         */
        enum class Stage(val canRetry: Boolean, val closeEndsProcess: Boolean) {
            /** The mark could not be saved: nothing was done. */
            BEFORE_RESET(canRetry = true, closeEndsProcess = false),

            /**
             * Upstream's reset failed and the mark is gone: the stored profile stays. Like
             * upstream's own reset, it may have deleted part of the wallet; running it again is safe.
             */
            RESET(canRetry = true, closeEndsProcess = false),

            /**
             * Upstream's reset failed and the mark stays: the switch is still due, and the next
             * start tries again (a switch being finished, or a mark that could not be removed).
             */
            RESET_MARK_KEPT(canRetry = true, closeEndsProcess = true),

            /** The wallet was reset but the new profile not saved: the next start finishes it. */
            AFTER_RESET(canRetry = false, closeEndsProcess = true),

            /**
             * The new profile is saved but the app could not restart: the next start uses it. Only
             * a restarter that returns reaches it: AndroidAppRestarter ends the process even when
             * the start fails.
             */
            RESTART(canRetry = false, closeEndsProcess = true),
        }
    }
}

/** The profile switch: one per app, one switch at a time. */
interface ProfileSwitcher {
    /** The profile of a switch whose process ended after its reset started, if this build has it. */
    suspend fun pendingSwitch(): ProfileId?

    /**
     * Switches to [target]. Refused unless the switch rules allow it and, when the wallet has a
     * PIN, the session is unlocked: the check and the start are one step, ordered with the
     * session's lock. Then the switch is marked, upstream's reset runs, the new profile is saved
     * with the mark removed in one write, and the app restarts. It runs in the switcher's own
     * scope: the caller's cancel ends only its wait. A call for the target of the switch already
     * running waits for that one.
     */
    suspend fun switchTo(target: ProfileId): SwitchOutcome

    /**
     * Finishes the pending switch without asking again: its PIN was given before its reset
     * started, and finishing only completes that confirmed reset. Upstream's reset runs again,
     * which upstream says is safe; when it fails the mark stays, since the switch is still due.
     */
    suspend fun finishPendingSwitch(): SwitchOutcome

    /**
     * Ends the process without starting the app again, so that the next start reads what the disk
     * holds ([SwitchOutcome.Failed.Stage.closeEndsProcess]).
     */
    fun endProcess()
}

/**
 * Decides whether and when a switch runs: the switch rules, the session and one switch at a
 * time; [steps] does the switch. [scope] lives as long as the app, so a switch outlives the
 * screen that started it. [restarter] is the app's one, which [steps] also uses.
 */
class ProfileSwitcherImpl(
    private val active: ActiveProfile,
    private val store: ProfileStore,
    private val rule: ProfileSwitchRule,
    private val sessionController: SessionController,
    private val pinStorageController: PinStorageController,
    private val steps: SwitchSteps,
    private val restarter: AppRestarter,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ProfileSwitcher {
    /** [finishing]: a caller finishing a pending switch waits for this one, so its mark must stay. */
    private class Running(val target: Profile, val switch: Deferred<SwitchOutcome>, val finishing: AtomicBoolean)

    private val lock = Any()
    private var running: Running? = null

    override suspend fun pendingSwitch(): ProfileId? = withContext(dispatcher) { store.pendingSwitch()?.id }

    override suspend fun switchTo(target: ProfileId): SwitchOutcome {
        val outcome = when (val check = rule.check(active, target)) {
            is SwitchCheck.Allowed -> runCatching { pinStorageController.hasPin() }
                .onFailure { if (it is CancellationException) throw it }
                .fold(
                    onSuccess = { hasPin -> start(check.target, guarded = hasPin) },
                    onFailure = { steps.failed(SwitchOutcome.Failed.Stage.BEFORE_RESET, check.target, it) },
                )
            SwitchCheck.AlreadyActive, SwitchCheck.NotInThisBuild ->
                SwitchOutcome.Refused(SwitchOutcome.Refused.Reason.NOT_ALLOWED)
        }
        return outcome.afterFailedWrites()
    }

    override suspend fun finishPendingSwitch(): SwitchOutcome {
        val profile = withContext(dispatcher) { store.pendingSwitch() }
        val outcome = if (profile == null) {
            SwitchOutcome.Refused(SwitchOutcome.Refused.Reason.NOTHING_PENDING)
        } else {
            withContext(dispatcher) { startOnce(profile, finishing = true) }.awaitOrRefused()
        }
        return outcome.afterFailedWrites()
    }

    /** After a failed write the disk, not this process's memory, decides: see [SwitchOutcome.Failed]. */
    private fun SwitchOutcome.afterFailedWrites(): SwitchOutcome = when {
        !steps.writeFailed -> this
        this is SwitchOutcome.Refused -> copy(closeEndsProcess = true)
        this is SwitchOutcome.Failed -> copy(canRetry = false, closeEndsProcess = true)
        else -> this
    }

    override fun endProcess() = restarter.end()

    /** With [guarded] (the wallet has a PIN), the switch starts only inside the session's unlocked check. */
    private suspend fun start(profile: Profile, guarded: Boolean): SwitchOutcome {
        var started: Deferred<SwitchOutcome>? = null
        val unlocked = if (guarded) {
            sessionController.runIfUnlocked { started = startOnce(profile, finishing = false) }
        } else {
            started = startOnce(profile, finishing = false)
            true
        }
        return if (unlocked) started.awaitOrRefused() else SwitchOutcome.Refused(SwitchOutcome.Refused.Reason.LOCKED)
    }

    private suspend fun Deferred<SwitchOutcome>?.awaitOrRefused(): SwitchOutcome =
        this?.await() ?: SwitchOutcome.Refused(SwitchOutcome.Refused.Reason.ALREADY_RUNNING)

    /**
     * The switch to [profile] in [scope]; while one runs, that one if it has the same target (a
     * screen made again, or the start gate's route, waits for it), else null. A caller [finishing]
     * a pending switch read its mark before; a switch that ended since may have removed it (a
     * failed reset), so with none running the mark is read again here, under the lock. Without
     * it, the caller gets the outcome of the switch that ended, when it went to the same profile
     * (only that switch removes the mark), as the switch's own screen does; else nothing is due.
     */
    private fun startOnce(profile: Profile, finishing: Boolean): Deferred<SwitchOutcome>? = synchronized(lock) {
        val current = running
        val idle = current == null || !current.switch.isActive
        when {
            idle && finishing && store.pendingSwitch()?.id != profile.id ->
                current?.takeIf { it.target.id == profile.id }?.switch
                    ?: CompletableDeferred(SwitchOutcome.Refused(SwitchOutcome.Refused.Reason.NOTHING_PENDING))
            idle -> {
                val keepMark = AtomicBoolean(finishing)
                scope.async(dispatcher) { steps.run(profile, markSaved = finishing, keepMark = keepMark::get) }
                    .also { running = Running(profile, it, keepMark) }
            }
            current.target.id == profile.id -> current.switch.also { if (finishing) current.finishing.set(true) }
            else -> null
        }
    }
}

/**
 * One switch, once it may run: the mark, upstream's reset, the new profile saved with the mark
 * removed in one write, the restart. Every failure, an exception included, ends as a
 * [SwitchOutcome.Failed] whose stage says what the disk holds, so no failure escapes to the
 * caller or repeats at every start. [resetController]: upstream's reset, made when a switch runs,
 * as upstream's reset screen gets its own (upstream binds it as a factory; making it reaches the
 * wallet's database). [restarter] ends the process; nothing after it runs on a phone. One
 * instance serves the app's switches: [writeFailed] holds for the rest of the process.
 */
class SwitchSteps(
    private val store: ProfileStore,
    private val resetController: () -> WalletCoreResetController,
    private val restarter: AppRestarter,
    private val logController: LogController,
) {
    /**
     * A write to the store failed in this process: SharedPreferences changes its memory before it
     * writes, so from here on this process may not see what the disk holds.
     */
    @Volatile
    var writeFailed = false
        private set

    /**
     * The first step that fails, or the restart. [markSaved]: the switch a process left
     * unfinished, whose mark is on the disk already. [keepMark]: whether a failed reset keeps the
     * mark, read when it fails (a caller finishing the switch may join it while it runs).
     */
    suspend fun run(profile: Profile, markSaved: Boolean, keepMark: () -> Boolean): SwitchOutcome =
        (if (markSaved) null else mark(profile))
            ?: reset(profile, keepMark)
            ?: save(profile)
            ?: restart(profile)

    /** A mark that could not be saved may still be in memory: it is removed again, once. */
    private fun mark(profile: Profile): SwitchOutcome.Failed? =
        write { store.markSwitch(profile) }.exceptionOrNull()?.let { error ->
            write { store.clearSwitchMark() }
            failed(SwitchOutcome.Failed.Stage.BEFORE_RESET, profile, error)
        }

    /**
     * Upstream's reset. When it fails (also when its controller cannot be made, and then nothing
     * was deleted), the mark goes and the stored profile stays, unless the switch is being
     * finished: then the switch is still due, and the mark stays for the next start.
     */
    private suspend fun reset(profile: Profile, keepMark: () -> Boolean): SwitchOutcome.Failed? {
        val result = runCatching { resetController().resetWallet() }
            .onFailure { if (it is CancellationException) throw it }
        val failure = result.exceptionOrNull()
            ?: (result.getOrNull() as? ResetWalletPartialState.Failure)?.let { ResetFailure(it.errorMessage) }
            ?: return null
        val markGone = !keepMark() && write { store.clearSwitchMark() }.isSuccess
        val stage = if (markGone) SwitchOutcome.Failed.Stage.RESET else SwitchOutcome.Failed.Stage.RESET_MARK_KEPT
        return failed(stage, profile, failure)
    }

    private fun save(profile: Profile): SwitchOutcome.Failed? =
        write { store.completeSwitch(profile) }.exceptionOrNull()?.let {
            failed(SwitchOutcome.Failed.Stage.AFTER_RESET, profile, it)
        }

    private fun restart(profile: Profile): SwitchOutcome {
        logController.i { "grnetlab: switched to the profile ${profile.id.value}; the app restarts" }
        return runCatching { restarter.restart() }.fold(
            onSuccess = { SwitchOutcome.Restarting },
            onFailure = { failed(SwitchOutcome.Failed.Stage.RESTART, profile, it) },
        )
    }

    private fun write(change: () -> Unit): Result<Unit> = runCatching(change).onFailure { writeFailed = true }

    internal fun failed(stage: SwitchOutcome.Failed.Stage, profile: Profile, error: Throwable): SwitchOutcome.Failed {
        val detail = if (error is ResetFailure) error.message else error.stackTraceToString()
        logController.e { "grnetlab: the switch to the profile ${profile.id.value} failed ($stage): $detail" }
        val message = if (error is ResetFailure) error.message else "${error::class.simpleName}: ${error.message}"
        return SwitchOutcome.Failed(stage, message)
    }

    /** Upstream's reset said it failed: its text is the whole story, with no stack of ours. */
    private class ResetFailure(override val message: String) : Exception(message)
}
