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

package gr.grnet.eudiwallet.setup.interactor

import eu.europa.ec.startupfeature.interactor.SplashInteractor
import eu.europa.ec.startupfeature.interactor.SplashRoutePartialState
import gr.grnet.eudiwallet.keyprotection.KeyProtectionRule
import gr.grnet.eudiwallet.keyprotection.adapter.check.StrongBoxCheck
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import gr.grnet.eudiwallet.upstream.profileswitch.ProfileSwitcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The start gate: upstream's splash interactor [inner], after three checks of ours.
 *
 * A switch that a process left unfinished after its reset started ([ProfileSwitcher]) goes to
 * the switch step, which finishes it: the app opens nothing else under the old profile.
 * Upstream's workers are not held: until the app is opened they may run under the old profile,
 * with that profile's own values, on the partly reset wallet.
 *
 * A wallet set up with a profile this build does not have ([ActiveProfile.Unknown]) goes to
 * the blocking screen instead: [inner] is not asked, since its route builds the wallet with
 * values that are not that profile's, and no StrongBox check starts, since no key is made there.
 *
 * Otherwise key protection's first-start wait: it starts this process's StrongBox check; on a
 * first start (StrongBox declared, no result ever stored) it waits for the check at most
 * [firstStartWait] before asking [inner], whose route already builds the wallet (it reads the
 * documents), so the first keys are made where the check's result puts them. It never cancels
 * the check: a keystore call blocks its thread, and the check stores its result whenever it
 * ends. Later starts never wait.
 */
class StartGateSplashInteractor(
    val inner: SplashInteractor,
    private val check: StrongBoxCheck,
    private val active: ActiveProfile,
    private val switcher: ProfileSwitcher,
    private val firstStartWait: Duration = FIRST_START_WAIT,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SplashInteractor {
    override suspend fun getAfterSplashRoute(): SplashRoutePartialState = when {
        switcher.pendingSwitch() != null ->
            SplashRoutePartialState.Success(route = GrnetlabScreens.ProfileSwitch.screenName)
        active is ActiveProfile.Unknown ->
            SplashRoutePartialState.Success(route = GrnetlabScreens.ProfileBlocked.screenRoute)
        else -> {
            waitForTheFirstCheck()
            inner.getAfterSplashRoute()
        }
    }

    private suspend fun waitForTheFirstCheck() {
        // The state reads the check's preferences file: off the main thread, as upstream's route.
        withContext(dispatcher) {
            val running = check.start()
            if (KeyProtectionRule.waitsAtStart(check.state)) {
                withTimeoutOrNull(firstStartWait) { running.join() }
            }
        }
    }

    companion object {
        /**
         * The check makes two keys with attestation, signs with them and verifies. A working
         * StrongBox has finished inside this wait, a failing one took about 36 s to fail
         * (ADR-0006, its updates). A check that ends later leaves that first session's keys in
         * the TEE.
         */
        val FIRST_START_WAIT: Duration = 5.seconds
    }
}
