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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import eu.europa.ec.uilogic.component.AppIcons
import eu.europa.ec.uilogic.component.content.ContentErrorConfig
import eu.europa.ec.uilogic.component.content.ContentScreen
import eu.europa.ec.uilogic.component.content.ScreenNavigateAction
import eu.europa.ec.uilogic.component.utils.SPACING_SMALL
import eu.europa.ec.uilogic.component.wrap.BottomSheetTextDataUi
import eu.europa.ec.uilogic.component.wrap.SimpleBottomSheet
import eu.europa.ec.uilogic.component.wrap.WrapCard
import eu.europa.ec.uilogic.component.wrap.WrapIconButton
import eu.europa.ec.uilogic.component.wrap.WrapModalBottomSheet
import eu.europa.ec.uilogic.component.wrap.rememberWrapModalBottomSheetState
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.component.ChoiceRow
import gr.grnet.eudiwallet.setup.ui.component.SetupPage
import gr.grnet.eudiwallet.setup.ui.profiles.model.ProfileUi

/** The profiles of this build, the switch between them and the check of the open one's servers. */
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
            ProfilesNote(onExplain = { viewModel.setEvent(Event.ExplanationOpened) })
            WrapCard(modifier = Modifier.fillMaxWidth()) {
                state.profiles.forEach { profile -> ProfileRow(profile, state, viewModel::setEvent) }
            }
        }
    }

    if (state.isExplained) {
        ProfilesExplanation(onClose = { viewModel.setEvent(Event.ExplanationClosed) })
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                Effect.Navigation.Pop -> navController.popBackStack()
            }
        }
    }
}

/** Above the list, so that the answers of a check do not push it down. */
@Composable
private fun ProfilesNote(onExplain: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(SPACING_SMALL.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(R.string.grnetlab_setup_profiles_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        WrapIconButton(
            iconData = AppIcons.Info,
            customTint = MaterialTheme.colorScheme.primary,
            onClick = onExplain,
        )
    }
}

/** Only the open profile can be checked, so only its row has the button and the answers. */
@Composable
private fun ProfileRow(profile: ProfileUi, state: State, onEventSend: (Event) -> Unit) {
    ChoiceRow(
        name = profile.name,
        isActive = profile.isActive,
        onSelect = { onEventSend(Event.ProfileSelected(profile)) },
        action = if (profile.isActive) {
            {
                OutlinedButton(enabled = !state.isChecking, onClick = { onEventSend(Event.CheckServers) }) {
                    Text(text = stringResource(R.string.grnetlab_check))
                }
            }
        } else {
            null
        },
    )
    if (profile.isActive && state.servers.isNotEmpty()) ServerAnswers(state.servers)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfilesExplanation(onClose: () -> Unit) {
    WrapModalBottomSheet(onDismissRequest = onClose, sheetState = rememberWrapModalBottomSheetState()) {
        SimpleBottomSheet(
            textData = BottomSheetTextDataUi(
                title = stringResource(R.string.grnetlab_setup_profiles),
                message = stringResource(R.string.grnetlab_setup_profiles_explanation),
            ),
        )
    }
}
