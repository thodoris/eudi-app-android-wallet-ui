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
import gr.grnet.eudiwallet.setup.ui.setup.model.ProfileUi

/** What the setup screen shows. */
interface SetupInteractor {
    /** The profiles of this build, in their order, the active one marked. */
    fun getProfiles(): List<ProfileUi>
}

/** [profiles]: the profiles compiled into the app; [active]: the one this process runs with. */
class SetupInteractorImpl(
    private val active: ActiveProfile,
    private val profiles: List<Profile>,
) : SetupInteractor {
    override fun getProfiles(): List<ProfileUi> = profiles.map { profile ->
        ProfileUi(id = profile.id.value, name = profile.name, isActive = profile.id == active.id)
    }
}
