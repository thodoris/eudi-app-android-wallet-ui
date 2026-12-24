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

package gr.grnet.eudiwallet.setup.ui.language

import androidx.lifecycle.viewModelScope
import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.setup.interactor.LanguageInteractor
import gr.grnet.eudiwallet.setup.interactor.LanguagePartialState
import gr.grnet.eudiwallet.setup.ui.language.model.LanguageUi
import kotlinx.coroutines.launch

data class State(
    val languages: List<LanguageUi>,
    val isChanging: Boolean = false,
    val error: String? = null,
) : ViewState

sealed class Event : ViewEvent {
    /** The screen shows, also when Android made it again in another language. */
    data object Shown : Event()
    data object Pop : Event()
    data class LanguageSelected(val language: LanguageUi) : Event()
    data object ErrorClosed : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Pop : Navigation()
    }
}

/** The app's language. Selecting another one changes it at once, and the app starts again locked. */
class LanguageViewModel(
    private val interactor: LanguageInteractor,
) : MviViewModel<Event, State, Effect>() {
    override fun setInitialState(): State = State(languages = interactor.getLanguages())

    override fun handleEvents(event: Event) {
        when (event) {
            Event.Shown -> setState { copy(languages = interactor.getLanguages()) }
            // The app is about to start again: another screen would only flash.
            Event.Pop -> if (!viewState.value.isChanging) setEffect { Effect.Navigation.Pop }
            is Event.LanguageSelected -> if (!event.language.isActive) changeTo(event.language)
            Event.ErrorClosed -> setState { copy(error = null) }
        }
    }

    private fun changeTo(language: LanguageUi) {
        if (viewState.value.isChanging) return
        setState { copy(isChanging = true) }
        viewModelScope.launch {
            when (val result = interactor.changeTo(language)) {
                LanguagePartialState.Restarting -> Unit
                is LanguagePartialState.Failure -> setState { copy(isChanging = false, error = result.error) }
            }
        }
    }
}
