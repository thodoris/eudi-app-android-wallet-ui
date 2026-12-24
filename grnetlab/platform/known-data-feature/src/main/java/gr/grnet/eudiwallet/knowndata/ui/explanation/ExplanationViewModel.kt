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

package gr.grnet.eudiwallet.knowndata.ui.explanation

import androidx.lifecycle.viewModelScope
import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.knowndata.interactor.ExplanationInteractor
import gr.grnet.eudiwallet.knowndata.interactor.ExplanationPartialState
import gr.grnet.eudiwallet.knowndata.model.ExplanationUi
import gr.grnet.eudiwallet.knowndata.navigation.KnownDataScreens
import gr.grnet.eudiwallet.knowndata.navigation.transactionRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class State(
    val isLoading: Boolean = true,
    /** Null until the history has been read, and when it has no request at all. */
    val explanation: ExplanationUi? = null,
    val error: String? = null,
) : ViewState

sealed class Event : ViewEvent {
    /** [requestId]: the one to explain; null for the newest. */
    data class Load(val requestId: String?) : Event()
    data object Pop : Event()
    data class DetailsSelected(val requestId: String) : Event()
    data object OthersSelected : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Pop : Navigation()
        data class SwitchScreen(val screenRoute: String) : Navigation()
    }
}

/**
 * One request explained; read again each time the screen is shown, since upstream's details, which
 * it leads to, can delete it. Then the screen of that request closes, and the newest's shows the next.
 */
class ExplanationViewModel(
    private val interactor: ExplanationInteractor,
) : MviViewModel<Event, State, Effect>() {
    private var loading: Job? = null

    override fun setInitialState(): State = State()

    override fun handleEvents(event: Event) {
        when (event) {
            is Event.Load -> load(event.requestId)
            Event.Pop -> setEffect { Effect.Navigation.Pop }
            is Event.DetailsSelected ->
                setEffect { Effect.Navigation.SwitchScreen(transactionRoute(event.requestId)) }
            Event.OthersSelected ->
                setEffect { Effect.Navigation.SwitchScreen(KnownDataScreens.Requests.screenRoute) }
        }
    }

    private fun load(requestId: String?) {
        loading?.cancel()
        setState { copy(isLoading = explanation == null, error = null) }
        loading = viewModelScope.launch {
            when (val result = interactor.explain(requestId)) {
                is ExplanationPartialState.Success ->
                    setState { copy(isLoading = false, explanation = result.explanation) }
                ExplanationPartialState.NotFound -> if (requestId == null) {
                    setState { copy(isLoading = false, explanation = null) }
                } else {
                    setEffect { Effect.Navigation.Pop }
                }
                is ExplanationPartialState.Failure -> setState { copy(isLoading = false, error = result.error) }
            }
        }
    }
}
