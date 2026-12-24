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

package gr.grnet.eudiwallet.setup.ui.advanced

import androidx.lifecycle.viewModelScope
import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.setup.interactor.AdvancedInteractor
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import gr.grnet.eudiwallet.setup.ui.advanced.model.AdvancedSwitch
import gr.grnet.eudiwallet.setup.ui.advanced.model.AdvancedSwitchUi
import kotlinx.coroutines.launch

data class State(val switches: List<AdvancedSwitchUi> = emptyList()) : ViewState

sealed class Event : ViewEvent {
    data object Init : Event()
    data object Pop : Event()
    data class SwitchTapped(val switch: AdvancedSwitch) : Event()
    data object DiagnosticsSelected : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Pop : Navigation()
        data class SwitchScreen(val screenRoute: String) : Navigation()
    }
}

/** The page "Advanced": upstream's switches for tests, and the way to the diagnostics. */
class AdvancedViewModel(
    private val interactor: AdvancedInteractor,
) : MviViewModel<Event, State, Effect>() {
    override fun setInitialState(): State = State()

    override fun handleEvents(event: Event) {
        when (event) {
            Event.Init -> viewModelScope.launch { showSwitches() }
            Event.Pop -> setEffect { Effect.Navigation.Pop }
            is Event.SwitchTapped -> viewModelScope.launch {
                interactor.toggle(event.switch)
                showSwitches()
            }
            Event.DiagnosticsSelected -> setEffect {
                Effect.Navigation.SwitchScreen(GrnetlabScreens.Diagnostics.screenRoute)
            }
        }
    }

    private suspend fun showSwitches() {
        val switches = interactor.getSwitches()
        setState { copy(switches = switches) }
    }
}
