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

package gr.grnet.eudiwallet.knowndata.ui.requests

import androidx.lifecycle.viewModelScope
import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.knowndata.interactor.ExplanationInteractor
import gr.grnet.eudiwallet.knowndata.interactor.RequestsPartialState
import gr.grnet.eudiwallet.knowndata.model.RequestRowUi
import gr.grnet.eudiwallet.knowndata.navigation.explanationRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class State(
    /** Null until the history has been read. */
    val requests: List<RequestRowUi>? = null,
    val error: String? = null,
) : ViewState

sealed class Event : ViewEvent {
    data object Load : Event()
    data object Pop : Event()
    data class RequestSelected(val request: RequestRowUi) : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Pop : Navigation()
        data class SwitchScreen(val screenRoute: String) : Navigation()
    }
}

/** The requests for data, newest first; read again each time the screen is shown. */
class RequestsViewModel(
    private val interactor: ExplanationInteractor,
) : MviViewModel<Event, State, Effect>() {
    private var loading: Job? = null

    override fun setInitialState(): State = State()

    override fun handleEvents(event: Event) {
        when (event) {
            Event.Load -> load()
            Event.Pop -> setEffect { Effect.Navigation.Pop }
            is Event.RequestSelected ->
                setEffect { Effect.Navigation.SwitchScreen(explanationRoute(event.request.requestId)) }
        }
    }

    private fun load() {
        loading?.cancel()
        setState { copy(error = null) }
        loading = viewModelScope.launch {
            when (val result = interactor.getRequests()) {
                is RequestsPartialState.Success -> setState { copy(requests = result.requests) }
                is RequestsPartialState.Failure -> setState { copy(error = result.error) }
            }
        }
    }
}
