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

import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import gr.grnet.eudiwallet.setup.ui.setup.model.ProfileUi

/** What the blocking screen shows, and its way out. */
interface ProfileBlockedInteractor {
    /** The id of the stored profile, which this build does not have. */
    fun getStoredProfileId(): String

    /** The profiles of this build, any of which the wallet may switch to; none is active. */
    fun getProfiles(): List<ProfileUi>

    /**
     * The way into the switch to [profileId], once the user has confirmed it (SwitchRoutes): the
     * wallet is still locked from its start, so the PIN screen also unlocks it.
     */
    suspend fun getSwitchRoute(profileId: String): String
}

/** [active]: the profile this process runs with; the start gate leads here only when it is unknown. */
class ProfileBlockedInteractorImpl(
    private val active: ActiveProfile,
    private val profiles: List<Profile>,
    private val switchRoutes: SwitchRoutes,
) : ProfileBlockedInteractor {
    override fun getStoredProfileId(): String = active.id.value

    override fun getProfiles(): List<ProfileUi> = profiles.map { profile ->
        ProfileUi(id = profile.id.value, name = profile.name, isActive = profile.id == active.id)
    }

    override suspend fun getSwitchRoute(profileId: String): String =
        switchRoutes.routeTo(profileId, lockedStart = true, back = GrnetlabScreens.ProfileBlocked)
}
