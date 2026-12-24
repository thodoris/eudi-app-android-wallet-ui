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

package gr.grnet.eudiwallet.setup.ui.profiles

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import eu.europa.ec.uilogic.component.content.ContentErrorConfig
import eu.europa.ec.uilogic.component.content.ContentScreen
import eu.europa.ec.uilogic.component.content.ScreenNavigateAction
import eu.europa.ec.uilogic.component.wrap.WrapCard
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.component.ChoiceRow
import gr.grnet.eudiwallet.setup.ui.component.SetupPage

/** The profiles of this build, and the switch between them. */
@Composable
fun ProfilesScreen(
    navController: NavController,
    viewModel: ProfilesViewModel,
) {
    val state: State by viewModel.viewState.collectAsStateWithLifecycle()

    ContentScreen(
        isLoading = state.isSwitching,
        navigatableAction = ScreenNavigateAction.BACKABLE,
        onBack = { viewModel.setEvent(Event.Pop) },
        contentErrorConfig = state.switchError?.let { error ->
            ContentErrorConfig(
                errorSubTitle = error,
                onCancel = { viewModel.setEvent(Event.SwitchErrorClosed) },
            )
        },
    ) { paddingValues ->
        SetupPage(title = stringResource(R.string.grnetlab_setup_profiles), paddingValues = paddingValues) {
            WrapCard(modifier = Modifier.fillMaxWidth()) {
                state.profiles.forEach { profile ->
                    ChoiceRow(
                        name = profile.name,
                        isActive = profile.isActive,
                        onSelect = { viewModel.setEvent(Event.ProfileSelected(profile)) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.grnetlab_setup_profiles_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                Effect.Navigation.Pop -> navController.popBackStack()
            }
        }
    }
}
