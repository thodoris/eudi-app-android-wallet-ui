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

package gr.grnet.eudiwallet.setup.ui.language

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

/** The languages of the app, and the change between them. */
@Composable
fun LanguageScreen(
    navController: NavController,
    viewModel: LanguageViewModel,
) {
    val state: State by viewModel.viewState.collectAsStateWithLifecycle()

    ContentScreen(
        isLoading = state.isChanging,
        navigatableAction = ScreenNavigateAction.BACKABLE,
        onBack = { viewModel.setEvent(Event.Pop) },
        contentErrorConfig = state.error?.let { error ->
            ContentErrorConfig(
                errorSubTitle = error,
                onCancel = { viewModel.setEvent(Event.ErrorClosed) },
            )
        },
    ) { paddingValues ->
        SetupPage(title = stringResource(R.string.grnetlab_setup_language), paddingValues = paddingValues) {
            WrapCard(modifier = Modifier.fillMaxWidth()) {
                state.languages.forEach { language ->
                    ChoiceRow(
                        name = language.name,
                        isActive = language.isActive,
                        onSelect = { viewModel.setEvent(Event.LanguageSelected(language)) },
                    )
                }
            }
            Text(
                text = stringResource(R.string.grnetlab_setup_language_note),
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

    LaunchedEffect(Unit) {
        viewModel.setEvent(Event.Shown)
    }
}
