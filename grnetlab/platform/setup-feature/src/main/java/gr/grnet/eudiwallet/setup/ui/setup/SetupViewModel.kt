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

package gr.grnet.eudiwallet.setup.ui.setup

import androidx.lifecycle.viewModelScope
import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.setup.interactor.AboutWalletPartialState
import gr.grnet.eudiwallet.setup.interactor.SetupInteractor
import gr.grnet.eudiwallet.setup.interactor.SwitchRoutePartialState
import gr.grnet.eudiwallet.setup.ui.setup.model.AboutWalletUi
import gr.grnet.eudiwallet.setup.ui.setup.model.ProfileUi
import kotlinx.coroutines.launch

data class State(
    val isLoading: Boolean = false,
    val profiles: List<ProfileUi> = emptyList(),
    val about: AboutWalletUi? = null,
    val isCheckingKeys: Boolean = false,
    val error: String? = null,
    /** The profile whose switch the sheet asks to confirm; no sheet while null. */
    val switchTarget: ProfileUi? = null,
    /** Why a confirmed switch could not start; closing it returns to this screen. */
    val switchError: String? = null,
) : ViewState

sealed class Event : ViewEvent {
    data object Init : Event()
    data object Retry : Event()
    data object CheckKeysAgain : Event()
    data object Pop : Event()
    data class ProfileSelected(val profile: ProfileUi) : Event()
    data object SwitchConfirmed : Event()
    data object SwitchDismissed : Event()
    data object SwitchErrorClosed : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Pop : Navigation()
        data class SwitchScreen(val route: String) : Navigation()
    }
}

/**
 * The setup screen: the profiles of this build and the card "About this wallet", with "Check
 * again" for the StrongBox check. Selecting another profile asks to confirm its switch, then
 * leads into it (the PIN check, then the switch step).
 */
class SetupViewModel(
    private val interactor: SetupInteractor,
) : MviViewModel<Event, State, Effect>() {
    override fun setInitialState(): State = State()

    override fun handleEvents(event: Event) {
        when (event) {
            Event.Init, Event.Retry -> load()
            Event.CheckKeysAgain -> checkKeysAgain()
            Event.Pop -> setEffect { Effect.Navigation.Pop }
            is Event.ProfileSelected -> if (!event.profile.isActive) setState { copy(switchTarget = event.profile) }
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

    private fun load() {
        if (viewState.value.isLoading) return
        setState { copy(isLoading = true, error = null, profiles = interactor.getProfiles()) }
        viewModelScope.launch {
            val result = interactor.getAboutWallet()
            setState { copy(isLoading = false).showing(result) }
        }
    }

    /** One check at a time; the card stays as it was until the check has finished. */
    private fun checkKeysAgain() {
        if (viewState.value.isCheckingKeys) return
        setState { copy(isCheckingKeys = true) }
        viewModelScope.launch {
            val result = interactor.checkKeysAgain()
            setState { copy(isCheckingKeys = false).showing(result) }
        }
    }

    /** The card, or the error that takes its place; each caller ends only its own wait. */
    private fun State.showing(result: AboutWalletPartialState): State = when (result) {
        is AboutWalletPartialState.Success -> copy(about = result.about, error = null)
        is AboutWalletPartialState.Failure -> copy(error = result.error)
    }
}
