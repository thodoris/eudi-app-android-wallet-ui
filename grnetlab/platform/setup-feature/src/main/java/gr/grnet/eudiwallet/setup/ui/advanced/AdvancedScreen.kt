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

package gr.grnet.eudiwallet.setup.ui.advanced

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import eu.europa.ec.uilogic.component.AppIcons
import eu.europa.ec.uilogic.component.content.ContentScreen
import eu.europa.ec.uilogic.component.content.ScreenNavigateAction
import eu.europa.ec.uilogic.component.utils.OncePerViewModelEffect
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import gr.grnet.eudiwallet.setup.ui.component.MenuEntry
import gr.grnet.eudiwallet.setup.ui.component.MenuList
import gr.grnet.eudiwallet.setup.ui.component.SetupPage
import gr.grnet.eudiwallet.setup.ui.component.menuRowData

/** What a tester or a developer sets, and the diagnostics; reached from Settings. */
@Composable
fun AdvancedScreen(
    navController: NavController,
    viewModel: AdvancedViewModel,
) {
    val state: State by viewModel.viewState.collectAsStateWithLifecycle()

    ContentScreen(
        navigatableAction = ScreenNavigateAction.BACKABLE,
        onBack = { viewModel.setEvent(Event.Pop) },
    ) { paddingValues ->
        SetupPage(title = stringResource(R.string.grnetlab_advanced_title), paddingValues = paddingValues) {
            val switches = state.switches.map { row ->
                MenuEntry(row.data, onClick = { viewModel.setEvent(Event.SwitchTapped(row.switch)) })
            }
            val diagnostics = menuRowData(
                id = GrnetlabScreens.Diagnostics.screenRoute,
                title = stringResource(R.string.grnetlab_setup_diagnostics),
                note = stringResource(R.string.grnetlab_setup_diagnostics_text),
                icon = AppIcons.Search,
            )
            MenuList(switches + MenuEntry(diagnostics, onClick = { viewModel.setEvent(Event.DiagnosticsSelected) }))
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                Effect.Navigation.Pop -> navController.popBackStack()
                is Effect.Navigation.SwitchScreen -> navController.navigate(effect.screenRoute) {
                    launchSingleTop = true // two quick taps open it once
                }
            }
        }
    }

    OncePerViewModelEffect(viewModel) {
        viewModel.setEvent(Event.Init)
    }
}
