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

package gr.grnet.eudiwallet.setup.ui.profileswitch

import androidx.lifecycle.viewModelScope
import eu.europa.ec.uilogic.component.content.ContentErrorConfig
import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchInteractor
import gr.grnet.eudiwallet.setup.interactor.ProfileSwitchPartialState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class State(
    val isLoading: Boolean = false,
    val error: ContentErrorConfig? = null,
) : ViewState

sealed class Event : ViewEvent {
    data object Init : Event()
    data object Retry : Event()

    /** [endsProcess]: the failure left what only the next start may finish. */
    data class Close(val endsProcess: Boolean) : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object StartAgain : Navigation()
    }
}

/**
 * The switch step, as upstream's reset screen: it runs the switch to [profileId] once, or with
 * none finishes the switch a process left unfinished; the app then restarts. No way back while it
 * runs. When it fails, Retry (where it can help) runs it again, and Close starts the wallet again
 * at the splash, which decides from the wallet's state where to go, or ends the app when the next
 * start must finish the switch. The switcher, not this screen, checks the session.
 */
class ProfileSwitchViewModel(
    private val interactor: ProfileSwitchInteractor,
    private val profileId: String?,
) : MviViewModel<Event, State, Effect>() {
    private var switchJob: Job? = null

    override fun setInitialState(): State = State()

    override fun handleEvents(event: Event) {
        when (event) {
            Event.Init, Event.Retry -> switch()
            is Event.Close -> close(event.endsProcess)
        }
    }

    /** The process ends at once, so the next start reads only what is on the disk. */
    private fun close(endsProcess: Boolean) {
        if (endsProcess) {
            interactor.endProcess()
        } else {
            setEffect { Effect.Navigation.StartAgain }
        }
    }

    private fun switch() {
        if (switchJob?.isActive == true) return
        setState { copy(isLoading = true, error = null) }
        switchJob = viewModelScope.launch {
            val result = profileId?.let { interactor.switchTo(it) } ?: interactor.finishPendingSwitch()
            when (result) {
                // The process ends; the step stays as it is until then.
                ProfileSwitchPartialState.Restarting -> Unit
                is ProfileSwitchPartialState.Failure -> setState {
                    copy(
                        isLoading = false,
                        error = ContentErrorConfig(
                            errorSubTitle = result.error,
                            onRetry = { setEvent(Event.Retry) }.takeIf { result.canRetry },
                            onCancel = { setEvent(Event.Close(endsProcess = result.closeEndsProcess)) },
                        ),
                    )
                }
            }
        }
    }
}
