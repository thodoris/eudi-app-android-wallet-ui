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

import eu.europa.ec.resourceslogic.provider.ResourceProvider
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.servercheck.ServerCheck
import gr.grnet.eudiwallet.setup.ui.profiles.model.ProfileUi
import gr.grnet.eudiwallet.setup.ui.profiles.model.ServerUi
import gr.grnet.eudiwallet.setup.ui.profiles.model.toUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** What the profiles screen shows, the profile switch and the check of the open profile's servers. */
interface ProfilesInteractor : ProfileSwitchInteractor {
    /** The profiles of this build, in their order, the active one marked. */
    fun getProfiles(): List<ProfileUi>

    /** The open profile's servers and their answers, again with each one that comes; it asks when collected. */
    fun checkServers(): Flow<List<ServerUi>>
}

/** [profiles]: those compiled into the app; [active]: the one this process runs with. */
class ProfilesInteractorImpl(
    private val active: ActiveProfile,
    private val profiles: List<Profile>,
    switch: ProfileSwitchInteractor,
    private val serverCheck: ServerCheck,
    private val resourceProvider: ResourceProvider,
) : ProfilesInteractor, ProfileSwitchInteractor by switch {
    override fun getProfiles(): List<ProfileUi> = profiles.toUi(active)

    override fun checkServers(): Flow<List<ServerUi>> =
        serverCheck.run().map { answers -> answers.map { it.toUi(resourceProvider) } }
}
