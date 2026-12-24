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

import androidx.lifecycle.viewModelScope
import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.setup.interactor.ProfileBlockedInteractor
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchPartialState
import gr.grnet.eudiwallet.setup.ui.profiles.model.ProfileUi
import kotlinx.coroutines.launch

data class State(
    /** The stored profile id this build does not have. */
    val storedProfileId: String,
    /** The profiles of this build, any of which the wallet may switch to. */
    val profiles: List<ProfileUi>,
    val isSwitching: Boolean = false,
    val switchError: String? = null,
) : ViewState

sealed class Event : ViewEvent {
    /** "Close" or back: the app closes. */
    data object Close : Event()
    data class ProfileSelected(val profile: ProfileUi) : Event()
    data object SwitchErrorClosed : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Finish : Navigation()
    }
}

/**
 * The blocking screen of a wallet set up with a profile this build does not have. It names the
 * stored profile and closes the app, or switches to a profile of this build; the stored one's
 * wallet stays for a build that has it.
 */
class ProfileBlockedViewModel(
    private val interactor: ProfileBlockedInteractor,
) : MviViewModel<Event, State, Effect>() {
    override fun setInitialState(): State =
        State(storedProfileId = interactor.getStoredProfileId(), profiles = interactor.getProfiles())

    override fun handleEvents(event: Event) {
        when (event) {
            // Leaving during a switch would hide its failure, after which the app must end.
            Event.Close -> if (!viewState.value.isSwitching) setEffect { Effect.Navigation.Finish }
            is Event.ProfileSelected -> switchTo(event.profile)
            Event.SwitchErrorClosed -> interactor.endProcess()
        }
    }

    private fun switchTo(profile: ProfileUi) {
        if (viewState.value.isSwitching) return
        setState { copy(isSwitching = true) }
        viewModelScope.launch {
            when (val result = interactor.switchTo(profile.id)) {
                ProfileSwitchPartialState.Restarting -> Unit
                is ProfileSwitchPartialState.Failure ->
                    setState { copy(isSwitching = false, switchError = result.error) }
            }
        }
    }
}
