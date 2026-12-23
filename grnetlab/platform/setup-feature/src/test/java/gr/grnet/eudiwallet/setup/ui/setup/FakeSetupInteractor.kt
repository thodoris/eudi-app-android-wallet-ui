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

package gr.grnet.eudiwallet.setup.ui.setup

import gr.grnet.eudiwallet.setup.interactor.AboutWalletPartialState
import gr.grnet.eudiwallet.setup.interactor.SetupInteractor
import gr.grnet.eudiwallet.setup.interactor.SwitchRoutePartialState
import gr.grnet.eudiwallet.setup.ui.setup.model.AboutWalletUi
import gr.grnet.eudiwallet.setup.ui.setup.model.ProfileUi
import kotlinx.coroutines.CompletableDeferred

/**
 * The setup screen's interactor for its tests: returns [about] when read, after [readGate] if the
 * test sets one; "Check again" waits until the test completes [checked]; the way into a switch
 * fails with [switchFailure] if the test sets one.
 */
class FakeSetupInteractor(
    var about: AboutWalletPartialState = AboutWalletPartialState.Success(card()),
) : SetupInteractor {
    val checked = CompletableDeferred<AboutWalletPartialState>()
    var readGate: CompletableDeferred<Unit>? = null
    var switchFailure: SwitchRoutePartialState.Failure? = null
    var reads = 0
        private set
    var checks = 0
        private set

    override fun getProfiles(): List<ProfileUi> = PROFILES

    override suspend fun getAboutWallet(): AboutWalletPartialState {
        reads++
        readGate?.await()
        return about
    }

    override suspend fun checkKeysAgain(): AboutWalletPartialState {
        checks++
        return checked.await()
    }

    override suspend fun getSwitchRoute(profileId: String): SwitchRoutePartialState =
        switchFailure ?: SwitchRoutePartialState.Success("switch route to $profileId")

    companion object {
        val PROFILES = listOf(
            ProfileUi(id = "first", name = "First", isActive = true),
            ProfileUi(id = "second", name = "Second", isActive = false),
        )

        fun card(newKeys: String = "StrongBox", canCheckKeysAgain: Boolean = true) = AboutWalletUi(
            activeProfile = "First",
            issuers = listOf("https://issuer.example"),
            walletProviderHost = "https://provider.example",
            newKeys = newKeys,
            canCheckKeysAgain = canCheckKeysAgain,
        )
    }
}
