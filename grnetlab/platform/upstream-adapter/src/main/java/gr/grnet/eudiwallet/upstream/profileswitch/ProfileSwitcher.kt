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

            /** Another switch is running. */
            ALREADY_RUNNING,

            /** No switch was left unfinished. */
            NOTHING_PENDING,
        }
    }

    /** A step failed; [stage] says where, and so what the wallet's state is. */
    data class Failed(val stage: Stage, val message: String) : SwitchOutcome {
        enum class Stage {
            /** The mark could not be saved: nothing was done. */
            BEFORE_RESET,

            /**
             * Upstream's reset failed: the stored profile stays. Like upstream's own reset, it may
             * have deleted part of the wallet; running the switch again is safe.
             */
            RESET,

            /** The wallet was reset but the new profile not saved: the next start finishes it. */
            AFTER_RESET,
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
     * scope: the caller's cancel ends only its wait.
     */
    suspend fun switchTo(target: ProfileId): SwitchOutcome

    /**
     * Finishes the pending switch without asking again: its PIN was given before its reset
     * started, and finishing only completes that confirmed reset. Upstream's reset runs again,
     * which upstream says is safe.
     */
    suspend fun finishPendingSwitch(): SwitchOutcome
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
    private val lock = Any()
    private var running: Deferred<SwitchOutcome>? = null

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
            startOnce(profile).awaitOrRefused()
        }
    }

    /** With [guarded] (the wallet has a PIN), the switch starts only inside the session's unlocked check. */
    private suspend fun start(profile: Profile, guarded: Boolean): SwitchOutcome {
        var started: Deferred<SwitchOutcome>? = null
        val unlocked = if (guarded) {
            sessionController.runIfUnlocked { started = startOnce(profile) }
        } else {
            started = startOnce(profile)
            true
        }
        return if (unlocked) started.awaitOrRefused() else SwitchOutcome.Refused(SwitchOutcome.Refused.Reason.LOCKED)
    }

    private suspend fun Deferred<SwitchOutcome>?.awaitOrRefused(): SwitchOutcome =
        this?.await() ?: SwitchOutcome.Refused(SwitchOutcome.Refused.Reason.ALREADY_RUNNING)

    /** The switch to [profile] in [scope], or null while another runs. */
    private fun startOnce(profile: Profile): Deferred<SwitchOutcome>? = synchronized(lock) {
        if (running?.isActive == true) {
            null
        } else {
            scope.async(dispatcher) { steps.run(profile) }.also { running = it }
        }
    }
}

/**
 * One switch, once it may run: the mark, upstream's reset, the new profile saved with the mark
 * removed in one write, the restart. [resetController]: upstream's reset, made when a switch runs,
 * as upstream's reset screen gets its own (upstream binds it as a factory; making it reaches the
 * wallet's database). [restarter] ends the process; nothing after it runs on a phone.
 */
class SwitchSteps(
    private val store: ProfileStore,
    private val resetController: () -> WalletCoreResetController,
    private val restarter: AppRestarter,
    private val logController: LogController,
) {
    /** The first step that fails, or the restart. */
    suspend fun run(profile: Profile): SwitchOutcome =
        save(SwitchOutcome.Failed.Stage.BEFORE_RESET, profile) { store.markSwitch(profile) }
            ?: reset(profile)
            ?: save(SwitchOutcome.Failed.Stage.AFTER_RESET, profile) { store.completeSwitch(profile) }
            ?: restart(profile)

    private inline fun save(stage: SwitchOutcome.Failed.Stage, profile: Profile, write: () -> Unit) =
        runCatching(write).exceptionOrNull()?.let { failed(stage, profile, it) }

    /** Upstream's reset; when it fails, the mark goes and the stored profile stays. */
    private suspend fun reset(profile: Profile): SwitchOutcome.Failed? =
        when (val reset = resetController().resetWallet()) {
            ResetWalletPartialState.Success -> null
            is ResetWalletPartialState.Failure -> {
                runCatching { store.clearSwitchMark() }.onFailure { log(profile, it) }
                failed(SwitchOutcome.Failed.Stage.RESET, profile, IllegalStateException(reset.errorMessage))
            }
        }

    private fun restart(profile: Profile): SwitchOutcome {
        logController.i { "grnetlab: switched to the profile ${profile.id.value}; the app restarts" }
        restarter.restart()
        return SwitchOutcome.Restarting
    }

    private fun failed(stage: SwitchOutcome.Failed.Stage, profile: Profile, error: Throwable): SwitchOutcome.Failed {
        log(profile, error)
        return SwitchOutcome.Failed(stage, "${error::class.simpleName}: ${error.message}")
    }

    private fun log(profile: Profile, error: Throwable) = logController.e {
        "grnetlab: the switch to the profile ${profile.id.value} failed: ${error.stackTraceToString()}"
    }
}
