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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import eu.europa.ec.uilogic.component.content.ContentErrorConfig
import eu.europa.ec.uilogic.component.content.ContentScreen
import eu.europa.ec.uilogic.component.content.ContentTitle
import eu.europa.ec.uilogic.component.content.ScreenNavigateAction
import eu.europa.ec.uilogic.component.utils.SPACING_MEDIUM
import eu.europa.ec.uilogic.component.wrap.ButtonConfig
import eu.europa.ec.uilogic.component.wrap.ButtonType
import eu.europa.ec.uilogic.component.wrap.WrapButton
import eu.europa.ec.uilogic.component.wrap.WrapCard
import eu.europa.ec.uilogic.extension.finish
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.profileswitch.ProfileSwitchSheet
import gr.grnet.eudiwallet.setup.ui.setup.ProfileRow

/**
 * Shown instead of login, so a locked wallet stays here (our ConfigUILogic counts it as a login
 * screen). Links that arrive are kept as upstream keeps them before login, and nothing here
 * opens them. Its ways out: close the app, or switch to a profile of this build.
 */
@Composable
fun ProfileBlockedScreen(
    navController: NavController,
    viewModel: ProfileBlockedViewModel,
) {
    val state: State by viewModel.viewState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    ContentScreen(
        navigatableAction = ScreenNavigateAction.NONE,
        onBack = { viewModel.setEvent(Event.Close) },
        contentErrorConfig = state.switchError?.let { error ->
            ContentErrorConfig(
                errorSubTitle = error,
                onCancel = { viewModel.setEvent(Event.SwitchErrorClosed) },
            )
        },
    ) { paddingValues ->
        Content(
            state = state,
            onEventSend = viewModel::setEvent,
            paddingValues = paddingValues,
        )
    }

    state.switchTarget?.let { target ->
        ProfileSwitchSheet(
            profileName = target.name,
            onConfirm = { viewModel.setEvent(Event.SwitchConfirmed) },
            onDismiss = { viewModel.setEvent(Event.SwitchDismissed) },
        )
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                Effect.Navigation.Finish -> context.finish()
                is Effect.Navigation.SwitchScreen -> navController.navigate(effect.route)
            }
        }
    }
}

@Composable
private fun Content(
    state: State,
    onEventSend: (Event) -> Unit,
    paddingValues: PaddingValues,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(SPACING_MEDIUM.dp),
    ) {
        ContentTitle(
            modifier = Modifier.fillMaxWidth(),
            title = stringResource(R.string.grnetlab_profile_blocked_title),
            subtitle = stringResource(R.string.grnetlab_profile_blocked_text, state.storedProfileId),
        )
        WrapButton(
            modifier = Modifier.fillMaxWidth(),
            buttonConfig = ButtonConfig(
                type = ButtonType.PRIMARY,
                onClick = { onEventSend(Event.Close) },
            ),
        ) {
            Text(text = stringResource(R.string.grnetlab_profile_blocked_close))
        }
        Text(
            text = stringResource(R.string.grnetlab_profile_blocked_switch),
            style = MaterialTheme.typography.bodyLarge,
        )
        WrapCard(modifier = Modifier.fillMaxWidth()) {
            state.profiles.forEach { profile ->
                ProfileRow(profile, onSelect = { onEventSend(Event.ProfileSelected(profile)) })
            }
        }
    }
}
