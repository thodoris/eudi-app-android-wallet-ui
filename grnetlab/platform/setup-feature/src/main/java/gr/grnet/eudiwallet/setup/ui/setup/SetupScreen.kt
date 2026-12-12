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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import eu.europa.ec.uilogic.component.SectionTitle
import eu.europa.ec.uilogic.component.content.ContentErrorConfig
import eu.europa.ec.uilogic.component.content.ContentScreen
import eu.europa.ec.uilogic.component.content.ContentTitle
import eu.europa.ec.uilogic.component.content.ScreenNavigateAction
import eu.europa.ec.uilogic.component.utils.OncePerViewModelEffect
import eu.europa.ec.uilogic.component.utils.SPACING_MEDIUM
import eu.europa.ec.uilogic.component.utils.SPACING_SMALL
import eu.europa.ec.uilogic.component.wrap.ButtonConfig
import eu.europa.ec.uilogic.component.wrap.ButtonType
import eu.europa.ec.uilogic.component.wrap.WrapButton
import eu.europa.ec.uilogic.component.wrap.WrapCard
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.setup.model.AboutWalletUi
import gr.grnet.eudiwallet.setup.ui.setup.model.ProfileUi
import kotlinx.coroutines.flow.Flow

/** The setup screen, reached from Settings. */
@Composable
fun SetupScreen(
    navController: NavController,
    viewModel: SetupViewModel,
) {
    val state: State by viewModel.viewState.collectAsStateWithLifecycle()

    ContentScreen(
        isLoading = state.isLoading,
        navigatableAction = ScreenNavigateAction.BACKABLE,
        onBack = { viewModel.setEvent(Event.Pop) },
        contentErrorConfig = state.error?.let { error ->
            ContentErrorConfig(
                errorSubTitle = error,
                onCancel = { viewModel.setEvent(Event.Pop) },
                onRetry = { viewModel.setEvent(Event.Retry) },
            )
        },
    ) { paddingValues ->
        Content(
            state = state,
            effectFlow = viewModel.effect,
            onEventSend = viewModel::setEvent,
            onNavigationRequested = { navigationEffect ->
                when (navigationEffect) {
                    Effect.Navigation.Pop -> navController.popBackStack()
                }
            },
            paddingValues = paddingValues,
        )
    }

    OncePerViewModelEffect(viewModel) {
        viewModel.setEvent(Event.Init)
    }
}

@Composable
private fun Content(
    state: State,
    effectFlow: Flow<Effect>,
    onEventSend: (Event) -> Unit,
    onNavigationRequested: (Effect.Navigation) -> Unit,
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
            title = stringResource(R.string.grnetlab_setup_title),
        )
        SectionTitle(
            modifier = Modifier.fillMaxWidth(),
            text = stringResource(R.string.grnetlab_setup_profiles),
        )
        WrapCard(modifier = Modifier.fillMaxWidth()) {
            state.profiles.forEach { profile -> ProfileRow(profile) }
        }
        state.about?.let { about ->
            SectionTitle(
                modifier = Modifier.fillMaxWidth(),
                text = stringResource(R.string.grnetlab_setup_about),
            )
            AboutWalletCard(
                about = about,
                isCheckingKeys = state.isCheckingKeys,
                onCheckKeysAgain = { onEventSend(Event.CheckKeysAgain) },
            )
        }
    }

    LaunchedEffect(Unit) {
        effectFlow.collect { effect ->
            when (effect) {
                is Effect.Navigation -> onNavigationRequested(effect)
            }
        }
    }
}

@Composable
private fun ProfileRow(profile: ProfileUi) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(SPACING_MEDIUM.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = profile.name,
            style = MaterialTheme.typography.bodyLarge,
        )
        if (profile.isActive) {
            Text(
                text = stringResource(R.string.grnetlab_setup_profile_active),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun AboutWalletCard(
    about: AboutWalletUi,
    isCheckingKeys: Boolean,
    onCheckKeysAgain: () -> Unit,
) {
    WrapCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(SPACING_MEDIUM.dp),
            verticalArrangement = Arrangement.spacedBy(SPACING_MEDIUM.dp),
        ) {
            LabelledValues(stringResource(R.string.grnetlab_setup_about_profile), listOf(about.activeProfile))
            LabelledValues(stringResource(R.string.grnetlab_setup_about_issuers), about.issuers)
            LabelledValues(
                stringResource(R.string.grnetlab_setup_about_wallet_provider),
                listOf(about.walletProviderHost),
            )
            LabelledValues(stringResource(R.string.grnetlab_setup_about_new_keys), listOf(about.newKeys))
            Text(
                text = stringResource(R.string.grnetlab_setup_keys_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (about.canCheckKeysAgain) {
                WrapButton(
                    modifier = Modifier.fillMaxWidth(),
                    buttonConfig = ButtonConfig(
                        type = ButtonType.SECONDARY,
                        enabled = !isCheckingKeys,
                        onClick = onCheckKeysAgain,
                    ),
                ) {
                    Text(
                        text = stringResource(
                            if (isCheckingKeys) {
                                R.string.grnetlab_setup_keys_checking
                            } else {
                                R.string.grnetlab_setup_keys_check_again
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun LabelledValues(label: String, values: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(SPACING_SMALL.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        values.forEach { value ->
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
