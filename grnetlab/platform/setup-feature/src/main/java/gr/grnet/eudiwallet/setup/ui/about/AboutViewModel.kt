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

package gr.grnet.eudiwallet.setup.ui.about

import eu.europa.ec.dashboardfeature.interactor.SettingsInteractor
import eu.europa.ec.uilogic.mvi.MviViewModel
import eu.europa.ec.uilogic.mvi.ViewEvent
import eu.europa.ec.uilogic.mvi.ViewSideEffect
import eu.europa.ec.uilogic.mvi.ViewState
import eu.europa.ec.uilogic.serializer.UiSerializer
import gr.grnet.eudiwallet.setup.navigation.trustMarkRoute

/** [changelogUrl]: null in a build without a changelog, and then there is no row for it. */
data class State(
    val changelogUrl: String?,
    val couldNotOpen: String? = null,
) : ViewState

sealed class Event : ViewEvent {
    data object Pop : Event()
    data object TrustMarkSelected : Event()
    data object ChangelogSelected : Event()

    /** No app on the phone opens the page at [url]. */
    data class PageNotOpened(val url: String) : Event()
}

sealed class Effect : ViewSideEffect {
    sealed class Navigation : Effect() {
        data object Pop : Navigation()
        data class SwitchScreen(val screenRoute: String) : Navigation()
    }

    data class OpenPage(val url: String) : Effect()
}

/** The page "About EUDI Wallet": the way to upstream's page of the Trust Mark, and upstream's changelog. */
class AboutViewModel(
    private val settings: SettingsInteractor,
    private val serializer: UiSerializer,
) : MviViewModel<Event, State, Effect>() {
    override fun setInitialState(): State = State(changelogUrl = settings.getChangelogUrl())

    override fun handleEvents(event: Event) {
        when (event) {
            Event.Pop -> setEffect { Effect.Navigation.Pop }
            Event.TrustMarkSelected -> setEffect { Effect.Navigation.SwitchScreen(trustMarkRoute(serializer)) }
            Event.ChangelogSelected -> viewState.value.changelogUrl?.let { url ->
                setState { copy(couldNotOpen = null) }
                setEffect { Effect.OpenPage(url) }
            }
            is Event.PageNotOpened -> setState { copy(couldNotOpen = event.url) }
        }
    }
}
