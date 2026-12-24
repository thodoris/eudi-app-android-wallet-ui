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

package gr.grnet.eudiwallet.demos.ui.demos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import eu.europa.ec.uilogic.component.AppIcons
import eu.europa.ec.uilogic.component.content.ContentScreen
import eu.europa.ec.uilogic.component.content.ScreenNavigateAction
import eu.europa.ec.uilogic.component.utils.SPACING_MEDIUM
import eu.europa.ec.uilogic.component.utils.SPACING_SMALL
import eu.europa.ec.uilogic.component.wrap.WrapCard
import eu.europa.ec.uilogic.component.wrap.WrapIcon
import eu.europa.ec.uilogic.extension.throttledClickable
import gr.grnet.eudiwallet.demos.R
import gr.grnet.eudiwallet.demos.model.DemoRowUi
import gr.grnet.eudiwallet.demos.ui.component.DemoPage
import gr.grnet.eudiwallet.demos.ui.component.SmallText

/** The demos of this build. */
@Composable
fun DemosScreen(
    navController: NavController,
    viewModel: DemosViewModel,
) {
    val state: State by viewModel.viewState.collectAsStateWithLifecycle()

    ContentScreen(
        navigatableAction = ScreenNavigateAction.BACKABLE,
        onBack = { viewModel.setEvent(Event.Pop) },
    ) { paddingValues ->
        Content(
            demos = state.demos,
            onSelect = { viewModel.setEvent(Event.DemoSelected(it.id)) },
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
    demos: List<DemoRowUi>,
    onSelect: (DemoRowUi) -> Unit,
    paddingValues: PaddingValues,
) {
    DemoPage(title = stringResource(R.string.grnetlab_demos_title), paddingValues = paddingValues) {
        SmallText(stringResource(R.string.grnetlab_demos_note))
        WrapCard(modifier = Modifier.fillMaxWidth()) {
            demos.forEach { demo -> DemoRow(demo, onClick = { onSelect(demo) }) }
        }
    }
}

@Composable
private fun DemoRow(demo: DemoRowUi, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .throttledClickable(onClick = onClick)
            .padding(SPACING_MEDIUM.dp),
        horizontalArrangement = Arrangement.spacedBy(SPACING_MEDIUM.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(SPACING_SMALL.dp),
        ) {
            Text(
                text = demo.title,
                style = MaterialTheme.typography.bodyLarge,
            )
            SmallText(demo.shows)
        }
        WrapIcon(iconData = AppIcons.KeyboardArrowRight)
    }
}
