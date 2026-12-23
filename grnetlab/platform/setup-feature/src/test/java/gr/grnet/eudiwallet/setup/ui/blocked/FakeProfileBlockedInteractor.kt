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

package gr.grnet.eudiwallet.setup.ui.blocked

import gr.grnet.eudiwallet.setup.interactor.ProfileBlockedInteractor
import gr.grnet.eudiwallet.setup.interactor.SwitchRoutePartialState
import gr.grnet.eudiwallet.setup.ui.setup.model.ProfileUi

/**
 * The blocking screen's interactor for its tests, on a wallet whose stored profile is "we-build";
 * the way into a switch fails with [switchFailure] if the test sets one.
 */
class FakeProfileBlockedInteractor : ProfileBlockedInteractor {
    var switchFailure: SwitchRoutePartialState.Failure? = null

    override fun getStoredProfileId(): String = "we-build"

    override fun getProfiles(): List<ProfileUi> = PROFILES

    override suspend fun getSwitchRoute(profileId: String): SwitchRoutePartialState =
        switchFailure ?: SwitchRoutePartialState.Success("switch route to $profileId")

    companion object {
        val PROFILES = listOf(
            ProfileUi(id = "upstream-demo", name = "Upstream demo", isActive = false),
            ProfileUi(id = "upstream-dev", name = "Upstream dev", isActive = false),
        )
    }
}
