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

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import eu.europa.ec.uilogic.component.SectionTitle
import eu.europa.ec.uilogic.component.content.ContentScreen
import eu.europa.ec.uilogic.component.content.ScreenNavigateAction
import eu.europa.ec.uilogic.component.utils.OncePerViewModelEffect
import eu.europa.ec.uilogic.component.utils.SPACING_MEDIUM
import eu.europa.ec.uilogic.component.utils.SPACING_SMALL
import eu.europa.ec.uilogic.component.wrap.ButtonConfig
import eu.europa.ec.uilogic.component.wrap.ButtonType
import eu.europa.ec.uilogic.component.wrap.WrapButton
import eu.europa.ec.uilogic.component.wrap.WrapCard
import eu.europa.ec.uilogic.extension.openIntentChooser
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.component.MenuRow
import gr.grnet.eudiwallet.setup.ui.component.SetupPage
import gr.grnet.eudiwallet.setup.ui.diagnostics.model.AboutWalletUi
import eu.europa.ec.resourceslogic.R as UpstreamR

/** What to look at when something goes wrong: the log, and what this wallet uses. */
@Composable
fun DiagnosticsScreen(
    navController: NavController,
    viewModel: DiagnosticsViewModel,
) {
    val state: State by viewModel.viewState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    ContentScreen(
        navigatableAction = ScreenNavigateAction.BACKABLE,
        onBack = { viewModel.setEvent(Event.Pop) },
    ) { paddingValues ->
        SetupPage(title = stringResource(R.string.grnetlab_setup_diagnostics), paddingValues = paddingValues) {
            if (state.keepsLog) {
                SectionTitle(
                    modifier = Modifier.fillMaxWidth(),
                    text = stringResource(R.string.grnetlab_setup_log),
                )
                WrapCard(modifier = Modifier.fillMaxWidth()) {
                    MenuRow(
                        title = stringResource(UpstreamR.string.settings_screen_option_retrieve_logs),
                        detail = stringResource(R.string.grnetlab_setup_log_note),
                        onClick = { viewModel.setEvent(Event.ShareLog) },
                    )
                }
            }
            AboutWallet(state = state, onEventSend = viewModel::setEvent)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                Effect.Navigation.Pop -> navController.popBackStack()
                is Effect.ShareFiles -> context.share(effect.files)
            }
        }
    }

    OncePerViewModelEffect(viewModel) {
        viewModel.setEvent(Event.Init)
    }
}

/** As upstream's Settings shares them. */
private fun Context.share(files: List<Uri>) = openIntentChooser(
    intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
        putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(files))
        type = "text/*"
    },
    title = getString(UpstreamR.string.settings_intent_chooser_logs_share_title),
)

@Composable
private fun AboutWallet(state: State, onEventSend: (Event) -> Unit) {
    SectionTitle(
        modifier = Modifier.fillMaxWidth(),
        text = stringResource(R.string.grnetlab_setup_about),
    )
    state.error?.let { error ->
        AboutWalletError(
            error = error,
            canRetry = !state.isLoading,
            onRetry = { onEventSend(Event.Retry) },
        )
    }
    state.about?.let { about ->
        AboutWalletCard(
            about = about,
            isCheckingKeys = state.isCheckingKeys,
            onCheckKeysAgain = { onEventSend(Event.CheckKeysAgain) },
        )
    }
}

@Composable
private fun AboutWalletError(error: String, canRetry: Boolean, onRetry: () -> Unit) {
    WrapCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(SPACING_MEDIUM.dp),
            verticalArrangement = Arrangement.spacedBy(SPACING_MEDIUM.dp),
        ) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            SecondaryButton(
                text = stringResource(R.string.grnetlab_setup_try_again),
                enabled = canRetry,
                onClick = onRetry,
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
            // Without StrongBox no check runs, so there is no result to explain or repeat.
            if (about.canCheckKeysAgain) {
                Text(
                    text = stringResource(R.string.grnetlab_setup_keys_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SecondaryButton(
                    text = stringResource(
                        if (isCheckingKeys) {
                            R.string.grnetlab_setup_keys_checking
                        } else {
                            R.string.grnetlab_setup_keys_check_again
                        },
                    ),
                    enabled = !isCheckingKeys,
                    onClick = onCheckKeysAgain,
                )
            }
        }
    }
}

@Composable
private fun SecondaryButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    WrapButton(
        modifier = Modifier.fillMaxWidth(),
        buttonConfig = ButtonConfig(
            type = ButtonType.SECONDARY,
            enabled = enabled,
            onClick = onClick,
        ),
    ) {
        Text(text = text)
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
