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

package gr.grnet.eudiwallet.setup.ui.setup

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import eu.europa.ec.uilogic.component.SectionTitle
import eu.europa.ec.uilogic.component.content.ContentScreen
import eu.europa.ec.uilogic.component.content.ScreenNavigateAction
import eu.europa.ec.uilogic.component.wrap.WrapCard
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import gr.grnet.eudiwallet.setup.ui.component.MenuRow
import gr.grnet.eudiwallet.setup.ui.component.SetupPage
import gr.grnet.eudiwallet.setup.ui.setup.model.SetupMenuUi

/** The menu "Wallet setup", reached from Settings. */
@Composable
fun SetupScreen(
    navController: NavController,
    viewModel: SetupViewModel,
) {
    val state: State by viewModel.viewState.collectAsStateWithLifecycle()

    ContentScreen(
        navigatableAction = ScreenNavigateAction.BACKABLE,
        onBack = { viewModel.setEvent(Event.Pop) },
    ) { paddingValues ->
        Content(
            menu = state.menu,
            onOpen = { route -> viewModel.setEvent(Event.RowSelected(route)) },
            paddingValues = paddingValues,
        )
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                Effect.Navigation.Pop -> navController.popBackStack()
                is Effect.Navigation.SwitchScreen -> navController.navigate(effect.screenRoute)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.setEvent(Event.Shown)
    }
}

@Composable
private fun Content(
    menu: SetupMenuUi,
    onOpen: (route: String) -> Unit,
    paddingValues: PaddingValues,
) {
    SetupPage(title = stringResource(R.string.grnetlab_setup_title), paddingValues = paddingValues) {
        WrapCard(modifier = Modifier.fillMaxWidth()) {
            MenuRow(
                title = stringResource(R.string.grnetlab_setup_profiles),
                detail = menu.profile,
                onClick = { onOpen(GrnetlabScreens.Profiles.screenRoute) },
            )
            menu.language?.let { language ->
                MenuRow(
                    title = stringResource(R.string.grnetlab_setup_language),
                    detail = language,
                    onClick = { onOpen(GrnetlabScreens.Language.screenRoute) },
                )
            }
        }
        if (menu.tools.isNotEmpty()) {
            SectionTitle(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(R.string.grnetlab_setup_tools),
            )
            WrapCard(modifier = Modifier.fillMaxWidth()) {
                menu.tools.forEach { tool ->
                    MenuRow(
                        title = stringResource(tool.title),
                        detail = stringResource(tool.text),
                        onClick = { onOpen(tool.route) },
                    )
                }
            }
        }
        WrapCard(modifier = Modifier.fillMaxWidth()) {
            MenuRow(
                title = stringResource(R.string.grnetlab_setup_diagnostics),
                detail = stringResource(R.string.grnetlab_setup_diagnostics_text),
                onClick = { onOpen(GrnetlabScreens.Diagnostics.screenRoute) },
            )
        }
    }
}
