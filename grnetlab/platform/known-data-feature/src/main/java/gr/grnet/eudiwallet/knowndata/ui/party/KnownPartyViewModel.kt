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

package gr.grnet.eudiwallet.knowndata.ui.party

import androidx.lifecycle.viewModelScope
import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.knowndata.interactor.KnownDataInteractor
import gr.grnet.eudiwallet.knowndata.interactor.KnownPartyPartialState
import gr.grnet.eudiwallet.knowndata.model.KnownPartyUi
import gr.grnet.eudiwallet.knowndata.model.SharingUi
import gr.grnet.eudiwallet.knowndata.navigation.transactionRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class State(
    /** Null until the history has been read. */
    val party: KnownPartyUi? = null,
    val error: String? = null,
) : ViewState

sealed class Event : ViewEvent {
    /** [sharingId]: the one the screen was opened with. */
    data class Load(val sharingId: String) : Event()
    data object Pop : Event()
    data class SharingSelected(val sharing: SharingUi) : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Pop : Navigation()
        data class SwitchScreen(val screenRoute: String) : Navigation()
    }
}

/**
 * All one organisation received; read again each time the screen is shown, since upstream's
 * details, which it leads to, can delete an entry. The organisation is then found by any of the
 * sharings shown before; when none is left, the screen closes.
 */
class KnownPartyViewModel(
    private val interactor: KnownDataInteractor,
) : MviViewModel<Event, State, Effect>() {
    private var loading: Job? = null

    override fun setInitialState(): State = State()

    override fun handleEvents(event: Event) {
        when (event) {
            is Event.Load -> load(event.sharingId)
            Event.Pop -> setEffect { Effect.Navigation.Pop }
            is Event.SharingSelected ->
                setEffect { Effect.Navigation.SwitchScreen(transactionRoute(event.sharing.id)) }
        }
    }

    private fun load(sharingId: String) {
        loading?.cancel()
        setState { copy(error = null) }
        val sharingIds = viewState.value.party?.sharings?.map { it.id }?.toSet() ?: setOf(sharingId)
        loading = viewModelScope.launch {
            when (val result = interactor.getParty(sharingIds)) {
                is KnownPartyPartialState.Success -> setState { copy(party = result.party) }
                KnownPartyPartialState.Gone -> setEffect { Effect.Navigation.Pop }
                is KnownPartyPartialState.Failure -> setState { copy(error = result.error) }
            }
        }
    }
}
