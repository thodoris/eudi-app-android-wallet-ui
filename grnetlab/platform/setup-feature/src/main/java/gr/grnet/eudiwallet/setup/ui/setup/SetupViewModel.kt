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

import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.setup.interactor.SetupInteractor
import gr.grnet.eudiwallet.setup.ui.setup.model.SetupMenuUi

data class State(val menu: SetupMenuUi) : ViewState

sealed class Event : ViewEvent {
    data object Shown : Event()
    data object Pop : Event()
    data class RowSelected(val route: String) : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Pop : Navigation()
        data class SwitchScreen(val screenRoute: String) : Navigation()
    }
}

/** The menu "Wallet setup". It is read again each time it shows: Android's settings change the language too. */
class SetupViewModel(
    private val interactor: SetupInteractor,
) : MviViewModel<Event, State, Effect>() {
    override fun setInitialState(): State = State(interactor.getMenu())

    override fun handleEvents(event: Event) {
        when (event) {
            Event.Shown -> setState { copy(menu = interactor.getMenu()) }
            Event.Pop -> setEffect { Effect.Navigation.Pop }
            is Event.RowSelected -> setEffect { Effect.Navigation.SwitchScreen(event.route) }
        }
    }
}
