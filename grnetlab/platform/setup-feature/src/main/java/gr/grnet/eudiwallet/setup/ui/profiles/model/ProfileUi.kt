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

package gr.grnet.eudiwallet.setup.ui.profiles.model

import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.Profile

/** One profile of this build, as the profiles screen and the blocking screen list it. */
data class ProfileUi(
    val id: String,
    val name: String,
    val isActive: Boolean,
)

/** The profiles in their order, the [active] one marked; under an unknown one, none is. */
internal fun List<Profile>.toUi(active: ActiveProfile): List<ProfileUi> = map { profile ->
    ProfileUi(id = profile.id.value, name = profile.name, isActive = profile.id == active.id)
}

/** The profile's name, or the stored id of one this build does not have. */
internal val ActiveProfile.shownName: String
    get() = (this as? ActiveProfile.Known)?.profile?.name ?: id.value
