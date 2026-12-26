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

package gr.grnet.eudiwallet.setup.ui.notifications

import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.notices.adapter.NoticesState
import gr.grnet.eudiwallet.setup.interactor.NotificationsInteractor

data class State(
    /** Null until the page has read it. */
    val notices: NoticesState? = null,
    /** Android answered for the user, without asking: only the phone's settings are left. */
    val isAskingOver: Boolean = false,
) : ViewState {
    val canAsk: Boolean get() = notices == NoticesState.NOT_ALLOWED && !isAskingOver
}

sealed class Event : ViewEvent {
    /** At first, and each time the user comes back, from Android's question or the phone's settings. */
    data object Shown : Event()

    data object ButtonTapped : Event()

    /**
     * [wasRefusedOnce], [isRefusedOnce]: Android's `shouldShowRequestPermissionRationale` before and
     * after its question, true only between a first refusal and the final one.
     */
    data class Answered(val isAllowed: Boolean, val wasRefusedOnce: Boolean, val isRefusedOnce: Boolean) : Event()

    data object Pop : Event()
}

sealed class Effect : ViewSideEffect {
    data object AskAndroid : Effect()
    data object OpenPhoneSettings : Effect()

    sealed class Navigation : Effect() {
        data object Pop : Navigation()
    }
}

/** The page "Notifications": what the user is told of, and the way to Android's switch for it. */
class NotificationsViewModel(
    private val interactor: NotificationsInteractor,
) : MviViewModel<Event, State, Effect>() {
    override fun setInitialState(): State = State()

    override fun handleEvents(event: Event) {
        when (event) {
            Event.Shown -> showState()
            Event.ButtonTapped -> setEffect {
                if (viewState.value.canAsk) Effect.AskAndroid else Effect.OpenPhoneSettings
            }
            is Event.Answered -> {
                // Never refused before or after, and still a no: Android did not show its question. A
                // question swiped away looks the same, so this lasts only until the page is left.
                val wasNotShown = !event.isAllowed && !event.wasRefusedOnce && !event.isRefusedOnce
                setState { copy(isAskingOver = wasNotShown) }
                showState()
            }
            Event.Pop -> setEffect { Effect.Navigation.Pop }
        }
    }

    private fun showState() {
        val notices = interactor.getState()
        setState { copy(notices = notices) }
    }
}
