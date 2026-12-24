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

package gr.grnet.eudiwallet.demos.ui.demos

import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.demos.interactor.DemosInteractor
import gr.grnet.eudiwallet.demos.model.DemoRowUi
import gr.grnet.eudiwallet.demos.navigation.demoRoute

data class State(val demos: List<DemoRowUi>) : ViewState

sealed class Event : ViewEvent {
    data object Shown : Event()
    data object Pop : Event()
    data class DemoSelected(val id: String) : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Pop : Navigation()
        data class SwitchScreen(val screenRoute: String) : Navigation()
    }
}

/** The list of demos. It is read again each time it shows: Android's settings change the language too. */
class DemosViewModel(
    private val interactor: DemosInteractor,
) : MviViewModel<Event, State, Effect>() {
    override fun setInitialState(): State = State(interactor.getDemos())

    override fun handleEvents(event: Event) {
        when (event) {
            Event.Shown -> setState { copy(demos = interactor.getDemos()) }
            Event.Pop -> setEffect { Effect.Navigation.Pop }
            is Event.DemoSelected -> setEffect { Effect.Navigation.SwitchScreen(demoRoute(event.id)) }
        }
    }
}
