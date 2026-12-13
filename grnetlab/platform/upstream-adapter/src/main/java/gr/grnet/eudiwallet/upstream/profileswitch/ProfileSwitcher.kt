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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext

/** How a switch ended, as far as its caller sees it. */
sealed interface SwitchOutcome {
    /** The new profile is saved and the app restarts: this process ends. */
    data object Restarting : SwitchOutcome

    /** Nothing was done. */
    data class Refused(val reason: Reason) : SwitchOutcome {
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

    /** A step failed; [stage] says where, and so what the wallet's state is. */
    data class Failed(val stage: Stage, val message: String) : SwitchOutcome {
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

            /** The new profile is saved but the app could not restart: the next start uses it. */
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
 * screen that started it.
 */
class ProfileSwitcherImpl(
    private val active: ActiveProfile,
    private val store: ProfileStore,
    private val rule: ProfileSwitchRule,
    private val sessionController: SessionController,
    private val pinStorageController: PinStorageController,
    private val steps: SwitchSteps,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ProfileSwitcher {
    private class Running(val target: Profile, val switch: Deferred<SwitchOutcome>)

    private val lock = Any()
    private var running: Running? = null

    override suspend fun pendingSwitch(): ProfileId? = withContext(dispatcher) { store.pendingSwitch()?.id }

    override suspend fun switchTo(target: ProfileId): SwitchOutcome = when (val check = rule.check(active, target)) {
        is SwitchCheck.Allowed -> start(check.target, guarded = pinStorageController.hasPin())
        SwitchCheck.AlreadyActive, SwitchCheck.NotInThisBuild ->
            SwitchOutcome.Refused(SwitchOutcome.Refused.Reason.NOT_ALLOWED)
    }

    override suspend fun finishPendingSwitch(): SwitchOutcome {
        val profile = withContext(dispatcher) { store.pendingSwitch() }
        return if (profile == null) {
            SwitchOutcome.Refused(SwitchOutcome.Refused.Reason.NOTHING_PENDING)
        } else {
            startOnce(profile, finishing = true).awaitOrRefused()
        }
    }

    override fun endProcess() = steps.endProcess()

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
     * screen made again, or the start gate's route, waits for it), else null.
     */
    private fun startOnce(profile: Profile, finishing: Boolean): Deferred<SwitchOutcome>? = synchronized(lock) {
        val current = running
        when {
            current == null || !current.switch.isActive ->
                scope.async(dispatcher) { steps.run(profile, finishing) }.also { running = Running(profile, it) }
            current.target.id == profile.id -> current.switch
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
 * wallet's database). [restarter] ends the process; nothing after it runs on a phone.
 */
class SwitchSteps(
    private val store: ProfileStore,
    private val resetController: () -> WalletCoreResetController,
    private val restarter: AppRestarter,
    private val logController: LogController,
) {
    /** The first step that fails, or the restart. [finishing]: the switch a process left unfinished. */
    suspend fun run(profile: Profile, finishing: Boolean): SwitchOutcome =
        mark(profile)
            ?: reset(profile, finishing)
            ?: save(profile)
            ?: restart(profile)

    fun endProcess() = restarter.end()

    /** A mark that could not be saved may still be in memory: it is removed again, once. */
    private fun mark(profile: Profile): SwitchOutcome.Failed? =
        runCatching { store.markSwitch(profile) }.exceptionOrNull()?.let { error ->
            runCatching { store.clearSwitchMark() }
            failed(SwitchOutcome.Failed.Stage.BEFORE_RESET, profile, error)
        }

    /**
     * Upstream's reset. When it fails (also when its controller cannot be made, and then nothing
     * was deleted), the mark goes and the stored profile stays, unless the switch is being
     * finished: then the switch is still due, and the mark stays for the next start.
     */
    private suspend fun reset(profile: Profile, finishing: Boolean): SwitchOutcome.Failed? {
        val result = runCatching { resetController().resetWallet() }
        val failure = result.exceptionOrNull()
            ?: (result.getOrNull() as? ResetWalletPartialState.Failure)?.let { ResetFailure(it.errorMessage) }
            ?: return null
        val markGone = !finishing && runCatching { store.clearSwitchMark() }.isSuccess
        val stage = if (markGone) SwitchOutcome.Failed.Stage.RESET else SwitchOutcome.Failed.Stage.RESET_MARK_KEPT
        return failed(stage, profile, failure)
    }

    private fun save(profile: Profile): SwitchOutcome.Failed? =
        runCatching { store.completeSwitch(profile) }.exceptionOrNull()?.let {
            failed(SwitchOutcome.Failed.Stage.AFTER_RESET, profile, it)
        }

    private fun restart(profile: Profile): SwitchOutcome {
        logController.i { "grnetlab: switched to the profile ${profile.id.value}; the app restarts" }
        return runCatching { restarter.restart() }.fold(
            onSuccess = { SwitchOutcome.Restarting },
            onFailure = { failed(SwitchOutcome.Failed.Stage.RESTART, profile, it) },
        )
    }

    private fun failed(stage: SwitchOutcome.Failed.Stage, profile: Profile, error: Throwable): SwitchOutcome.Failed {
        val detail = if (error is ResetFailure) error.message else error.stackTraceToString()
        logController.e { "grnetlab: the switch to the profile ${profile.id.value} failed ($stage): $detail" }
        val message = if (error is ResetFailure) error.message else "${error::class.simpleName}: ${error.message}"
        return SwitchOutcome.Failed(stage, message)
    }

    /** Upstream's reset said it failed: its text is the whole story, with no stack of ours. */
    private class ResetFailure(override val message: String) : Exception(message)
}
