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

package gr.grnet.eudiwallet.demos.ui.demo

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import eu.europa.ec.uilogic.component.AppIcons
import eu.europa.ec.uilogic.component.SectionTitle
import eu.europa.ec.uilogic.component.content.ContentErrorConfig
import eu.europa.ec.uilogic.component.content.ContentScreen
import eu.europa.ec.uilogic.component.content.ScreenNavigateAction
import eu.europa.ec.uilogic.component.utils.LifecycleEffect
import eu.europa.ec.uilogic.component.utils.SPACING_MEDIUM
import eu.europa.ec.uilogic.component.utils.SPACING_SMALL
import eu.europa.ec.uilogic.component.wrap.ButtonConfig
import eu.europa.ec.uilogic.component.wrap.ButtonType
import eu.europa.ec.uilogic.component.wrap.WrapButton
import eu.europa.ec.uilogic.component.wrap.WrapCard
import eu.europa.ec.uilogic.component.wrap.WrapIcon
import eu.europa.ec.uilogic.extension.tryOpenInBrowser
import gr.grnet.eudiwallet.demos.R
import gr.grnet.eudiwallet.demos.model.DemoButtonUi
import gr.grnet.eudiwallet.demos.model.DemoStepUi
import gr.grnet.eudiwallet.demos.model.DemoTarget
import gr.grnet.eudiwallet.demos.model.DemoUi
import gr.grnet.eudiwallet.demos.model.PreparationUi
import gr.grnet.eudiwallet.demos.ui.component.DemoPage
import gr.grnet.eudiwallet.demos.ui.component.SmallText

/** The demo with [demoId]: what must be ready, then its steps. */
@Composable
fun DemoScreen(
    navController: NavController,
    viewModel: DemoViewModel,
    demoId: String,
) {
    val state: State by viewModel.viewState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    ContentScreen(
        isLoading = state.demo == null && state.error == null,
        navigatableAction = ScreenNavigateAction.BACKABLE,
        onBack = { viewModel.setEvent(Event.Pop) },
        contentErrorConfig = state.error?.let { error ->
            ContentErrorConfig(
                errorSubTitle = error,
                onCancel = { viewModel.setEvent(Event.Pop) },
                onRetry = { viewModel.setEvent(Event.Load(demoId)) },
            )
        },
    ) { paddingValues ->
        state.demo?.let { demo ->
            Content(
                demo = demo,
                onButton = { viewModel.setEvent(Event.ButtonPressed(it)) },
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
                is Effect.OpenPage -> if (!context.tryOpenInBrowser(effect.address.toUri())) {
                    viewModel.setEvent(Event.PageNotOpened(effect.address))
                }
            }
        }
    }

    LifecycleEffect(
        lifecycleOwner = LocalLifecycleOwner.current,
        lifecycleEvent = Lifecycle.Event.ON_RESUME,
    ) {
        viewModel.setEvent(Event.Load(demoId))
    }
}

@Composable
private fun Content(
    demo: DemoUi,
    onButton: (DemoTarget) -> Unit,
    paddingValues: PaddingValues,
) {
    DemoPage(title = demo.title, paddingValues = paddingValues) {
        Text(
            text = demo.shows,
            style = MaterialTheme.typography.bodyLarge,
        )
        Heading(stringResource(R.string.grnetlab_demos_prepare))
        demo.preparations.forEach { Preparation(it, onButton) }
        Heading(stringResource(R.string.grnetlab_demos_show))
        SmallText(stringResource(R.string.grnetlab_demos_come_back))
        demo.steps.forEach { Step(it, onButton) }
    }
}

/** A heading for a screen reader too, so that it can go from one part to the next. */
@Composable
private fun Heading(text: String) {
    SectionTitle(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { heading() },
        text = text,
    )
}

@Composable
private fun Preparation(preparation: PreparationUi, onButton: (DemoTarget) -> Unit) {
    CardColumn {
        Row(
            horizontalArrangement = Arrangement.spacedBy(SPACING_SMALL.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = preparation.name,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = preparation.status,
                style = MaterialTheme.typography.labelLarge,
                color = with(MaterialTheme.colorScheme) { if (preparation.isReady) primary else onSurfaceVariant },
            )
            if (preparation.isReady) {
                WrapIcon(iconData = AppIcons.Check, customTint = MaterialTheme.colorScheme.primary)
            }
        }
        preparation.help?.let { SmallText(it) }
        preparation.button?.let { Button(it, onButton) }
    }
}

@Composable
private fun Step(step: DemoStepUi, onButton: (DemoTarget) -> Unit) {
    CardColumn {
        Text(
            text = step.text,
            style = MaterialTheme.typography.bodyLarge,
        )
        step.button?.let { Button(it, onButton) }
        step.notice?.let { notice ->
            Text(
                text = stringResource(R.string.grnetlab_demos_notice),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = notice,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun CardColumn(content: @Composable () -> Unit) {
    WrapCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(SPACING_MEDIUM.dp),
            verticalArrangement = Arrangement.spacedBy(SPACING_SMALL.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun Button(button: DemoButtonUi, onButton: (DemoTarget) -> Unit) {
    WrapButton(
        modifier = Modifier.fillMaxWidth(),
        buttonConfig = ButtonConfig(
            type = ButtonType.SECONDARY,
            onClick = { onButton(button.target) },
        ),
    ) {
        Text(text = button.label)
    }
}
