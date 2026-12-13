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

package gr.grnet.eudiwallet.profile

/** Whether the wallet may switch to a profile, and to which. */
sealed interface SwitchCheck {
    /** A profile of this build that is not the active one: the switch resets the wallet. */
    data class Allowed(val target: Profile) : SwitchCheck

    /** No profile of this build has the id. */
    data object NotInThisBuild : SwitchCheck

    /** The wallet already runs with it: there is nothing to switch. */
    data object AlreadyActive : SwitchCheck
}

/**
 * The switch rules: the target is one of [profiles] and not the active one. Under a stored
 * profile this build does not have, every profile of [profiles] is allowed: the switch is that
 * wallet's way out of the blocking screen.
 */
class ProfileSwitchRule(
    private val profiles: List<Profile> = BuiltInProfiles.ALL,
) {
    fun check(active: ActiveProfile, target: ProfileId): SwitchCheck {
        val profile = profiles.find { it.id == target } ?: return SwitchCheck.NotInThisBuild
        return if (profile.id == active.id) SwitchCheck.AlreadyActive else SwitchCheck.Allowed(profile)
    }
}
