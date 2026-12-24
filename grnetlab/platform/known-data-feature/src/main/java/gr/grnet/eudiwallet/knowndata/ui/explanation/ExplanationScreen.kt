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

package gr.grnet.eudiwallet.knowndata.ui.explanation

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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import eu.europa.ec.uilogic.component.SectionTitle
import eu.europa.ec.uilogic.component.content.ContentErrorConfig
import eu.europa.ec.uilogic.component.content.ContentScreen
import eu.europa.ec.uilogic.component.content.ContentTitle
import eu.europa.ec.uilogic.component.content.ScreenNavigateAction
import eu.europa.ec.uilogic.component.utils.LifecycleEffect
import eu.europa.ec.uilogic.component.utils.SPACING_MEDIUM
import eu.europa.ec.uilogic.component.utils.SPACING_SMALL
import eu.europa.ec.uilogic.component.wrap.WrapCard
import gr.grnet.eudiwallet.knowndata.R
import gr.grnet.eudiwallet.knowndata.model.ExplanationSectionUi
import gr.grnet.eudiwallet.knowndata.model.ExplanationUi
import gr.grnet.eudiwallet.knowndata.ui.component.KnownDataRow

/** One request for data in plain words: the one with [requestId], or without it the newest. */
@Composable
fun ExplanationScreen(
    navController: NavController,
    viewModel: ExplanationViewModel,
    requestId: String?,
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
                onRetry = { viewModel.setEvent(Event.Load(requestId)) },
            )
        },
    ) { paddingValues ->
        if (!state.isLoading) {
            Content(
                explanation = state.explanation,
                onDetails = { viewModel.setEvent(Event.DetailsSelected(it.requestId)) },
                // Only the newest: the list leads to the others, which need no way back to it.
                onOthers = if (requestId == null) {
                    { viewModel.setEvent(Event.OthersSelected) }
                } else {
                    null
                },
                paddingValues = paddingValues,
            )
        }
    }

    // Outside the content, which an error replaces: back must still leave the screen.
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
        viewModel.setEvent(Event.Load(requestId))
    }
}

@Composable
private fun Content(
    explanation: ExplanationUi?,
    onDetails: (ExplanationUi) -> Unit,
    onOthers: (() -> Unit)?,
    paddingValues: PaddingValues,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(SPACING_MEDIUM.dp),
    ) {
        if (explanation == null) {
            NoRequest()
        } else {
            if (onOthers != null) {
                Text(
                    text = stringResource(R.string.grnetlab_explain_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Explanation(explanation)
            WrapCard(modifier = Modifier.fillMaxWidth()) {
                KnownDataRow(
                    title = stringResource(R.string.grnetlab_explain_details),
                    detail = stringResource(R.string.grnetlab_explain_details_text),
                    onClick = { onDetails(explanation) },
                )
                onOthers?.let {
                    KnownDataRow(
                        title = stringResource(R.string.grnetlab_explain_others),
                        detail = stringResource(R.string.grnetlab_explain_others_text),
                        onClick = it,
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.grnetlab_explain_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NoRequest() {
    ContentTitle(modifier = Modifier.fillMaxWidth(), title = stringResource(R.string.grnetlab_explain_title))
    Text(
        text = stringResource(R.string.grnetlab_explain_empty),
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun Explanation(explanation: ExplanationUi) {
    ContentTitle(modifier = Modifier.fillMaxWidth(), title = explanation.name)
    Text(
        text = explanation.outcome,
        style = MaterialTheme.typography.bodyLarge,
    )
    explanation.sections.forEach { Section(it) }
}

/** Its title is a heading, so that a screen reader can go from one to the next. */
@Composable
private fun Section(section: ExplanationSectionUi) {
    Column(verticalArrangement = Arrangement.spacedBy(SPACING_SMALL.dp)) {
        SectionTitle(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { heading() },
            text = section.title,
        )
        WrapCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(SPACING_MEDIUM.dp),
                verticalArrangement = Arrangement.spacedBy(SPACING_SMALL.dp),
            ) {
                section.items.forEach { item ->
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                section.text?.let { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = with(MaterialTheme.colorScheme) { if (section.isWarning) error else onSurfaceVariant },
                    )
                }
            }
        }
    }
}
