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

package gr.grnet.eudiwallet.setup.ui.diagnostics

import android.net.Uri
import androidx.lifecycle.viewModelScope
import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.setup.interactor.AboutWalletPartialState
import gr.grnet.eudiwallet.setup.interactor.DiagnosticsInteractor
import gr.grnet.eudiwallet.setup.ui.diagnostics.model.AboutWalletUi
import kotlinx.coroutines.launch

data class State(
    val keepsLog: Boolean,
    val isLoading: Boolean = false,
    val about: AboutWalletUi? = null,
    /** Why the card could not be read; it shows in the card's place, so that the log stays in reach. */
    val error: String? = null,
    val isCheckingKeys: Boolean = false,
) : ViewState

sealed class Event : ViewEvent {
    data object Init : Event()
    data object Retry : Event()
    data object CheckKeysAgain : Event()
    data object ShareLog : Event()
    data object Pop : Event()
}

sealed class Effect : ViewSideEffect {
    data class ShareFiles(val files: List<Uri>) : Effect()

    sealed class Navigation : Effect() {
        data object Pop : Navigation()
    }
}

/** The log, and the card "About this wallet" with "Check again" for the StrongBox check. */
class DiagnosticsViewModel(
    private val interactor: DiagnosticsInteractor,
) : MviViewModel<Event, State, Effect>() {
    override fun setInitialState(): State = State(keepsLog = interactor.keepsLog)

    override fun handleEvents(event: Event) {
        when (event) {
            Event.Init, Event.Retry -> load()
            Event.CheckKeysAgain -> checkKeysAgain()
            Event.ShareLog -> shareLog()
            Event.Pop -> setEffect { Effect.Navigation.Pop }
        }
    }

    private fun shareLog() {
        viewModelScope.launch {
            val files = interactor.getLogFiles()
            if (files.isNotEmpty()) setEffect { Effect.ShareFiles(files) }
        }
    }

    private fun load() {
        if (viewState.value.isLoading) return
        setState { copy(isLoading = true) }
        viewModelScope.launch {
            val result = interactor.getAboutWallet()
            setState { copy(isLoading = false).showing(result) }
        }
    }

    /** One check at a time; the card stays as it was until the check has finished. */
    private fun checkKeysAgain() {
        if (viewState.value.isCheckingKeys) return
        setState { copy(isCheckingKeys = true) }
        viewModelScope.launch {
            val result = interactor.checkKeysAgain()
            setState { copy(isCheckingKeys = false).showing(result) }
        }
    }

    /** The card, or the error that takes its place; each caller ends only its own wait. */
    private fun State.showing(result: AboutWalletPartialState): State = when (result) {
        is AboutWalletPartialState.Success -> copy(about = result.about, error = null)
        is AboutWalletPartialState.Failure -> copy(about = null, error = result.error)
    }
}
