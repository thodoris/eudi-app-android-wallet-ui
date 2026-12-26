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

package gr.grnet.eudiwallet.setup.ui.profiles

import gr.grnet.eudiwallet.setup.FakeSwitchInteractor
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchInteractor
import gr.grnet.eudiwallet.setup.interactor.ProfilesInteractor
import gr.grnet.eudiwallet.setup.ui.profiles.model.ProfileUi
import gr.grnet.eudiwallet.setup.ui.profiles.model.ServerUi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.consumeAsFlow

/** The profiles screen's interactor for its tests; a switch goes to [switch], a check shows [answers]. */
class FakeProfilesInteractor(
    val switch: FakeSwitchInteractor = FakeSwitchInteractor(),
) : ProfilesInteractor, ProfileSwitchInteractor by switch {
    val answers = Channel<List<ServerUi>>(Channel.UNLIMITED)
    var checks = 0

    override fun getProfiles(): List<ProfileUi> = PROFILES

    override fun checkServers(): Flow<List<ServerUi>> {
        checks++
        return answers.consumeAsFlow()
    }

    companion object {
        val PROFILES = listOf(
            ProfileUi(id = "first", name = "First", isActive = true),
            ProfileUi(id = "second", name = "Second", isActive = false),
        )
    }
}
