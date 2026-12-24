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
import eu.europa.ec.eudi.wallet.dcapi.registration.DCAPIRegistration
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.profile.ProfileStore
import gr.grnet.eudiwallet.profile.ProfileSwitchRule
import gr.grnet.eudiwallet.profile.SwitchCheck
import gr.grnet.eudiwallet.upstream.restart.CleanRestart
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** How a switch ended, as far as its caller sees it. */
sealed interface SwitchOutcome {
    /** The new profile is saved and the app restarts: this process ends. */
    data object Restarting : SwitchOutcome

    /** Not a profile of this build, or the open one: nothing was done. */
    data object Refused : SwitchOutcome

    /**
     * The new profile could not be saved. This process must end before the wallet is used again: it
     * may not see what the disk holds (SharedPreferences changes its memory before it writes).
     */
    data class Failed(val message: String) : SwitchOutcome
}

/** The profile switch, one per app. It deletes nothing: each profile keeps its own wallet. */
interface ProfileSwitcher {
    /**
     * Saves [target] as the open profile and restarts the app, which starts locked. It runs in
     * the switcher's own scope: the caller's cancel ends only its wait. A process makes one
     * switch: a later call gets the first one's outcome, since every outcome ends the process.
     */
    suspend fun switchTo(target: ProfileId): SwitchOutcome

    /** Ends the process without starting the app again, after a [SwitchOutcome.Failed]. */
    fun endProcess()
}

/**
 * Between the save and the end of the process, [restart] stops the background work, and then
 * [browserList], the documents Android offers to websites, kept outside the app, is emptied, so that
 * no website is offered the closed profile's; BrowserListRefill fills it. At most [listWait], and
 * neither step stops the switch.
 *
 * [scope] lives as long as the app.
 */
class ProfileSwitcherImpl(
    private val active: ActiveProfile,
    private val store: ProfileStore,
    private val rule: ProfileSwitchRule,
    private val browserList: () -> DCAPIRegistration,
    private val restart: CleanRestart,
    private val logController: LogController,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val listWait: Duration = 2.seconds,
) : ProfileSwitcher {
    private val lock = Any()
    private var switch: Deferred<SwitchOutcome>? = null

    override suspend fun switchTo(target: ProfileId): SwitchOutcome =
        when (val check = rule.check(active, target)) {
            is SwitchCheck.Allowed -> startOnce(check.target).await()
            SwitchCheck.AlreadyActive, SwitchCheck.NotInThisBuild -> SwitchOutcome.Refused
        }

    override fun endProcess() = restart.end()

    private fun startOnce(profile: Profile): Deferred<SwitchOutcome> = synchronized(lock) {
        switch ?: scope.async(dispatcher) { run(profile) }.also { switch = it }
    }

    private suspend fun run(profile: Profile): SwitchOutcome =
        runCatching { store.open(profile) }.fold(
            onSuccess = {
                restart.run("switched to the profile ${profile.id.value}") {
                    attempt("the browsers' list of documents was not emptied", listWait) {
                        browserList().unregisterCredentials()
                        true
                    }
                }
                SwitchOutcome.Restarting
            },
            onFailure = { error ->
                logController.e {
                    "grnetlab: the profile ${profile.id.value} could not be saved: ${error.stackTraceToString()}"
                }
                SwitchOutcome.Failed("${error::class.simpleName}: ${error.message}")
            },
        )
}
