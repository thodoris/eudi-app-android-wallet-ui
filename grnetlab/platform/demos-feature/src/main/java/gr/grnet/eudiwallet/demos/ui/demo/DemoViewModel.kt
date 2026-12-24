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

package gr.grnet.eudiwallet.demos.ui.demo

import androidx.lifecycle.viewModelScope
import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.demos.interactor.DemoPartialState
import gr.grnet.eudiwallet.demos.interactor.DemosInteractor
import gr.grnet.eudiwallet.demos.model.DemoTarget
import gr.grnet.eudiwallet.demos.model.DemoUi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class State(
    /** Null until the wallet has been read. */
    val demo: DemoUi? = null,
    val error: String? = null,
) : ViewState

sealed class Event : ViewEvent {
    data class Load(val demoId: String) : Event()
    data object Pop : Event()
    data class ButtonPressed(val target: DemoTarget) : Event()

    /** No app of the phone could open the page at [address]. */
    data class PageNotOpened(val address: String) : Event()
}

sealed class Effect : ViewSideEffect {
    data class OpenPage(val address: String) : Effect()

    sealed class Navigation : Effect() {
        data object Pop : Navigation()
        data class SwitchScreen(val screenRoute: String) : Navigation()
    }
}

/** One demo; the wallet is read again each time the screen is shown, so that the ticks are true. */
class DemoViewModel(
    private val interactor: DemosInteractor,
) : MviViewModel<Event, State, Effect>() {
    private var loading: Job? = null

    override fun setInitialState(): State = State()

    override fun handleEvents(event: Event) {
        when (event) {
            is Event.Load -> load(event.demoId)
            Event.Pop -> setEffect { Effect.Navigation.Pop }
            is Event.ButtonPressed -> when (val target = event.target) {
                is DemoTarget.Screen -> setEffect { Effect.Navigation.SwitchScreen(target.route) }
                is DemoTarget.Page -> setEffect { Effect.OpenPage(target.address) }
            }
            is Event.PageNotOpened -> setState { copy(error = interactor.pageNotOpened(event.address)) }
        }
    }

    private fun load(demoId: String) {
        loading?.cancel()
        setState { copy(error = null) }
        loading = viewModelScope.launch {
            when (val result = interactor.getDemo(demoId)) {
                is DemoPartialState.Success -> setState { copy(demo = result.demo) }
                DemoPartialState.NotFound -> setEffect { Effect.Navigation.Pop }
                is DemoPartialState.Failure -> setState { copy(error = result.error) }
            }
        }
    }
}
