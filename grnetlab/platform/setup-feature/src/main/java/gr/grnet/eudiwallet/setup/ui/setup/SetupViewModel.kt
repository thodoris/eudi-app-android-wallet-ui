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
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchPartialState
import gr.grnet.eudiwallet.setup.interactor.SetupInteractor
import gr.grnet.eudiwallet.setup.ui.setup.model.AboutWalletUi
import gr.grnet.eudiwallet.setup.ui.setup.model.ProfileUi
import gr.grnet.eudiwallet.setup.ui.setup.model.SetupTool
import kotlinx.coroutines.launch

data class State(
    val isLoading: Boolean = false,
    val profiles: List<ProfileUi> = emptyList(),
    val tools: List<SetupTool> = emptyList(),
    val about: AboutWalletUi? = null,
    val isCheckingKeys: Boolean = false,
    val error: String? = null,
    val isSwitching: Boolean = false,
    val switchError: String? = null,
) : ViewState

sealed class Event : ViewEvent {
    data object Init : Event()
    data object Retry : Event()
    data object CheckKeysAgain : Event()
    data object Pop : Event()
    data class ProfileSelected(val profile: ProfileUi) : Event()
    data object SwitchErrorClosed : Event()
    data class ToolSelected(val tool: SetupTool) : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Pop : Navigation()
        data class SwitchScreen(val screenRoute: String) : Navigation()
    }
}

/**
 * The setup screen: the profiles and the tools of this build, and the card "About this wallet",
 * with "Check again" for the StrongBox check. Selecting another profile switches to it at once: a switch
 * deletes nothing, and the app starts again locked. When it fails, closing the error ends the app.
 */
class SetupViewModel(
    private val interactor: SetupInteractor,
) : MviViewModel<Event, State, Effect>() {
    override fun setInitialState(): State = State()

    override fun handleEvents(event: Event) {
        when (event) {
            Event.Init, Event.Retry -> load()
            Event.CheckKeysAgain -> checkKeysAgain()
            // Leaving during a switch would hide its failure, after which the app must end.
            Event.Pop -> if (!viewState.value.isSwitching) setEffect { Effect.Navigation.Pop }
            is Event.ProfileSelected -> if (!event.profile.isActive) switchTo(event.profile)
            Event.SwitchErrorClosed -> interactor.endProcess()
            is Event.ToolSelected -> setEffect { Effect.Navigation.SwitchScreen(event.tool.route) }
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

    private fun load() {
        if (viewState.value.isLoading) return
        setState {
            copy(
                isLoading = true,
                error = null,
                profiles = interactor.getProfiles(),
                tools = interactor.getTools(),
            )
        }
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
