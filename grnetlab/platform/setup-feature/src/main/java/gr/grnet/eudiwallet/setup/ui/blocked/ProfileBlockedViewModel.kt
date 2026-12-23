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
import gr.grnet.eudiwallet.setup.interactor.SwitchRoutePartialState
import gr.grnet.eudiwallet.setup.ui.setup.model.ProfileUi
import kotlinx.coroutines.launch

data class State(
    /** The stored profile id this build does not have. */
    val storedProfileId: String,
    /** The profiles of this build, any of which the wallet may switch to. */
    val profiles: List<ProfileUi>,
    /** The profile whose switch the sheet asks to confirm; no sheet while null. */
    val switchTarget: ProfileUi? = null,
    /** Why a confirmed switch could not start; closing it returns to this screen. */
    val switchError: String? = null,
) : ViewState

sealed class Event : ViewEvent {
    /** "Close" or back: the app closes. */
    data object Close : Event()
    data class ProfileSelected(val profile: ProfileUi) : Event()
    data object SwitchConfirmed : Event()
    data object SwitchDismissed : Event()
    data object SwitchErrorClosed : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Finish : Navigation()
        data class SwitchScreen(val route: String) : Navigation()
    }
}

/**
 * The blocking screen of a wallet set up with a profile this build does not have. It names the
 * stored profile and closes the app, or switches to a profile of this build, which resets the
 * wallet: confirmed, then the PIN check, which also unlocks the wallet, then the switch step.
 */
class ProfileBlockedViewModel(
    private val interactor: ProfileBlockedInteractor,
) : MviViewModel<Event, State, Effect>() {
    override fun setInitialState(): State =
        State(storedProfileId = interactor.getStoredProfileId(), profiles = interactor.getProfiles())

    override fun handleEvents(event: Event) {
        when (event) {
            Event.Close -> setEffect { Effect.Navigation.Finish }
            is Event.ProfileSelected -> setState { copy(switchTarget = event.profile) }
            Event.SwitchConfirmed -> confirmSwitch()
            Event.SwitchDismissed -> setState { copy(switchTarget = null) }
            Event.SwitchErrorClosed -> setState { copy(switchError = null) }
        }
    }

    private fun confirmSwitch() {
        val target = viewState.value.switchTarget ?: return
        setState { copy(switchTarget = null, switchError = null) }
        viewModelScope.launch {
            when (val result = interactor.getSwitchRoute(target.id)) {
                is SwitchRoutePartialState.Success -> setEffect { Effect.Navigation.SwitchScreen(result.route) }
                is SwitchRoutePartialState.Failure -> setState { copy(switchError = result.error) }
            }
        }
    }
}
