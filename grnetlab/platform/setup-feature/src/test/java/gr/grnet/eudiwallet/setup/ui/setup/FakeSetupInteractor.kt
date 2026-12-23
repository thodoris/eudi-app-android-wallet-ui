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

import gr.grnet.eudiwallet.setup.FakeSwitchInteractor
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.interactor.AboutWalletPartialState
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchInteractor
import gr.grnet.eudiwallet.setup.interactor.SetupInteractor
import gr.grnet.eudiwallet.setup.ui.setup.model.AboutWalletUi
import gr.grnet.eudiwallet.setup.ui.setup.model.ProfileUi
import gr.grnet.eudiwallet.setup.ui.setup.model.SetupTool
import kotlinx.coroutines.CompletableDeferred

/**
 * The setup screen's interactor for its tests: returns [about] when read, after [readGate] if the
 * test sets one; "Check again" waits until the test completes [checked]; a switch goes
 * to [switch].
 */
class FakeSetupInteractor(
    var about: AboutWalletPartialState = AboutWalletPartialState.Success(card()),
    val switch: FakeSwitchInteractor = FakeSwitchInteractor(),
) : SetupInteractor, ProfileSwitchInteractor by switch {
    var toolList: List<SetupTool> = listOf(TOOL)
    val checked = CompletableDeferred<AboutWalletPartialState>()
    var readGate: CompletableDeferred<Unit>? = null
    var reads = 0
        private set
    var checks = 0
        private set

    override fun getProfiles(): List<ProfileUi> = PROFILES

    override fun getTools(): List<SetupTool> = toolList

    override suspend fun getAboutWallet(): AboutWalletPartialState {
        reads++
        readGate?.await()
        return about
    }

    override suspend fun checkKeysAgain(): AboutWalletPartialState {
        checks++
        return checked.await()
    }

    companion object {
        val PROFILES = listOf(
            ProfileUi(id = "first", name = "First", isActive = true),
            ProfileUi(id = "second", name = "Second", isActive = false),
        )

        /** Any texts of this module's will do that the screen does not show itself. */
        val TOOL = SetupTool(
            title = R.string.grnetlab_profile_blocked_title,
            text = R.string.grnetlab_profile_blocked_switch,
            route = "TOOL_ROUTE",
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
