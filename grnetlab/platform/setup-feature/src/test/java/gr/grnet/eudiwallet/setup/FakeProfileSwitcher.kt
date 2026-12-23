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

package gr.grnet.eudiwallet.setup

import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchInteractor
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchPartialState
import gr.grnet.eudiwallet.upstream.profileswitch.ProfileSwitcher
import gr.grnet.eudiwallet.upstream.profileswitch.SwitchOutcome

/** The app's profile switch, for our tests: answers [outcome] and notes each call. */
class FakeProfileSwitcher(var outcome: SwitchOutcome = SwitchOutcome.Restarting) : ProfileSwitcher {
    val calls = mutableListOf<String>()

    override suspend fun switchTo(target: ProfileId): SwitchOutcome {
        calls += "switchTo ${target.value}"
        return outcome
    }

    override fun endProcess() {
        calls += "endProcess"
    }
}

/** The screens' side of the switch: answers [result] and notes each call. */
class FakeSwitchInteractor(
    var result: ProfileSwitchPartialState = ProfileSwitchPartialState.Restarting,
) : ProfileSwitchInteractor {
    val calls = mutableListOf<String>()

    override suspend fun switchTo(profileId: String): ProfileSwitchPartialState {
        calls += "switchTo $profileId"
        return result
    }

    override fun endProcess() {
        calls += "endProcess"
    }
}
