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

package gr.grnet.eudiwallet.knowndata.ui.parties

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import eu.europa.ec.uilogic.component.content.ContentErrorConfig
import eu.europa.ec.uilogic.component.content.ContentScreen
import eu.europa.ec.uilogic.component.content.ContentTitle
import eu.europa.ec.uilogic.component.content.ScreenNavigateAction
import eu.europa.ec.uilogic.component.utils.LifecycleEffect
import eu.europa.ec.uilogic.component.utils.SPACING_MEDIUM
import eu.europa.ec.uilogic.component.wrap.WrapCard
import gr.grnet.eudiwallet.knowndata.R
import gr.grnet.eudiwallet.knowndata.model.KnownPartyRowUi
import gr.grnet.eudiwallet.knowndata.ui.component.KnownDataRow

/** The organisations that received data from this wallet. */
@Composable
fun KnownPartiesScreen(
    navController: NavController,
    viewModel: KnownPartiesViewModel,
) {
    val state: State by viewModel.viewState.collectAsStateWithLifecycle()

    ContentScreen(
        isLoading = state.parties == null && state.error == null,
        navigatableAction = ScreenNavigateAction.BACKABLE,
        onBack = { viewModel.setEvent(Event.Pop) },
        contentErrorConfig = state.error?.let { error ->
            ContentErrorConfig(
                errorSubTitle = error,
                onCancel = { viewModel.setEvent(Event.Pop) },
                onRetry = { viewModel.setEvent(Event.Load) },
            )
        },
    ) { paddingValues ->
        state.parties?.let { parties ->
            Content(
                parties = parties,
                onSelect = { viewModel.setEvent(Event.PartySelected(it)) },
                paddingValues = paddingValues,
            )
        }
    }

    // Outside Content, which an error replaces: back must still leave the screen.
    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                Effect.Navigation.Pop -> navController.popBackStack()
                is Effect.Navigation.SwitchScreen -> navController.navigate(effect.screenRoute)
            }
        }
    }

    LifecycleEffect(
        lifecycleOwner = LocalLifecycleOwner.current,
        lifecycleEvent = Lifecycle.Event.ON_RESUME,
    ) {
        viewModel.setEvent(Event.Load)
    }
}

@Composable
private fun Content(
    parties: List<KnownPartyRowUi>,
    onSelect: (KnownPartyRowUi) -> Unit,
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
            title = stringResource(R.string.grnetlab_known_data_title),
        )
        if (parties.isEmpty()) {
            Text(
                text = stringResource(R.string.grnetlab_known_data_empty),
                style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            WrapCard(modifier = Modifier.fillMaxWidth()) {
                parties.forEach { party ->
                    KnownDataRow(
                        title = party.name,
                        detail = party.summary,
                        warning = party.warning,
                        onClick = { onSelect(party) },
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.grnetlab_known_data_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
