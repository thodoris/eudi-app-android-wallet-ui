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
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.upstream.profileswitch.ProfileSwitcher
import gr.grnet.eudiwallet.upstream.profileswitch.SwitchOutcome

sealed interface ProfileSwitchPartialState {
    /** The new profile is saved and the app restarts: the screen stays as it is until then. */
    data object Restarting : ProfileSwitchPartialState

    /** Closing [error] ends the app ([ProfileSwitchInteractor.endProcess]). */
    data class Failure(val error: String) : ProfileSwitchPartialState
}

/** The profile switch, as the profiles screen and the blocking screen offer it. */
interface ProfileSwitchInteractor {
    /** Switches to the profile [profileId] names (ProfileSwitcher.switchTo). */
    suspend fun switchTo(profileId: String): ProfileSwitchPartialState

    /** Ends the app without starting it again; the next start reads what was saved. */
    fun endProcess()
}

/** [switcher]: the app's one profile switch; each outcome becomes the text the screen shows. */
class ProfileSwitchInteractorImpl(
    private val switcher: ProfileSwitcher,
    private val resourceProvider: ResourceProvider,
) : ProfileSwitchInteractor {
    override suspend fun switchTo(profileId: String): ProfileSwitchPartialState =
        when (val outcome = switcher.switchTo(ProfileId(profileId))) {
            SwitchOutcome.Restarting -> ProfileSwitchPartialState.Restarting
            SwitchOutcome.Refused ->
                ProfileSwitchPartialState.Failure(resourceProvider.getString(R.string.grnetlab_switch_refused))
            is SwitchOutcome.Failed ->
                ProfileSwitchPartialState.Failure(
                    "${resourceProvider.getString(R.string.grnetlab_switch_not_saved)} (${outcome.message})",
                )
        }

    override fun endProcess() = switcher.endProcess()
}
