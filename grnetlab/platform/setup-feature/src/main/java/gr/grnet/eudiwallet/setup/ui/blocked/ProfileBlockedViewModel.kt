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

package gr.grnet.eudiwallet.setup.ui.blocked

import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.setup.interactor.ProfileBlockedInteractor

data class State(
    /** The stored profile id this build does not have. */
    val storedProfileId: String,
) : ViewState

sealed class Event : ViewEvent {
    /** "Close" or back: the app closes; nothing else is reachable from here. */
    data object Close : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Finish : Navigation()
    }
}

/**
 * The blocking screen of a wallet set up with a profile this build does not have. It names the
 * stored profile and closes the app; the switch to a profile of this build (which resets the
 * wallet) comes with the profile switch.
 */
class ProfileBlockedViewModel(
    private val interactor: ProfileBlockedInteractor,
) : MviViewModel<Event, State, Effect>() {
    override fun setInitialState(): State = State(storedProfileId = interactor.getStoredProfileId())

    override fun handleEvents(event: Event) {
        when (event) {
            Event.Close -> setEffect { Effect.Navigation.Finish }
        }
    }
}
