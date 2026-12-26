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

import androidx.lifecycle.viewModelScope
import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchPartialState
import gr.grnet.eudiwallet.setup.interactor.ProfilesInteractor
import gr.grnet.eudiwallet.setup.ui.profiles.model.ProfileUi
import gr.grnet.eudiwallet.setup.ui.profiles.model.ServerUi
import kotlinx.coroutines.launch

data class State(
    val profiles: List<ProfileUi>,
    val isSwitching: Boolean = false,
    val switchError: String? = null,
    /** The open profile's servers, once their check was asked for. */
    val servers: List<ServerUi> = emptyList(),
    val isChecking: Boolean = false,
    val isExplained: Boolean = false,
) : ViewState

sealed class Event : ViewEvent {
    data object Pop : Event()
    data class ProfileSelected(val profile: ProfileUi) : Event()
    data object SwitchErrorClosed : Event()
    data object CheckServers : Event()
    data object ExplanationOpened : Event()
    data object ExplanationClosed : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Pop : Navigation()
    }
}

/**
 * The profiles of this build. Selecting another profile switches to it at once: a switch deletes
 * nothing, and the app starts again locked. When it fails, closing the error ends the app. The check
 * runs when asked for and stops when the screen is left; its answers are kept nowhere.
 */
class ProfilesViewModel(
    private val interactor: ProfilesInteractor,
) : MviViewModel<Event, State, Effect>() {
    override fun setInitialState(): State = State(profiles = interactor.getProfiles())

    override fun handleEvents(event: Event) {
        when (event) {
            // Leaving during a switch would hide its failure, after which the app must end.
            Event.Pop -> if (!viewState.value.isSwitching) setEffect { Effect.Navigation.Pop }
            is Event.ProfileSelected -> if (!event.profile.isActive) switchTo(event.profile)
            Event.SwitchErrorClosed -> interactor.endProcess()
            Event.CheckServers -> checkServers()
            Event.ExplanationOpened -> setState { copy(isExplained = true) }
            Event.ExplanationClosed -> setState { copy(isExplained = false) }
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

    private fun checkServers() {
        if (viewState.value.isChecking || viewState.value.isSwitching) return
        setState { copy(isChecking = true) }
        viewModelScope.launch {
            interactor.checkServers().collect { answers -> setState { copy(servers = answers) } }
            setState { copy(isChecking = false) }
        }
    }
}
