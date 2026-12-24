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

package gr.grnet.eudiwallet.setup.ui.about

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import eu.europa.ec.uilogic.component.AppIcons
import eu.europa.ec.uilogic.component.content.ContentScreen
import eu.europa.ec.uilogic.component.content.ScreenNavigateAction
import eu.europa.ec.uilogic.extension.tryOpenUrl
import gr.grnet.eudiwallet.setup.R
import gr.grnet.eudiwallet.setup.ui.component.MenuEntry
import gr.grnet.eudiwallet.setup.ui.component.MenuList
import gr.grnet.eudiwallet.setup.ui.component.SetupPage
import gr.grnet.eudiwallet.setup.ui.component.menuRowData
import eu.europa.ec.resourceslogic.R as UpstreamR

/** What the EU says about this wallet, reached from the menu under upstream's own title. */
@Composable
fun AboutScreen(
    navController: NavController,
    viewModel: AboutViewModel,
) {
    val state: State by viewModel.viewState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    ContentScreen(
        navigatableAction = ScreenNavigateAction.BACKABLE,
        onBack = { viewModel.setEvent(Event.Pop) },
    ) { paddingValues ->
        SetupPage(title = stringResource(UpstreamR.string.trust_mark_about_title), paddingValues = paddingValues) {
            MenuList(
                listOfNotNull(
                    MenuEntry(trustMarkRow(), onClick = { viewModel.setEvent(Event.TrustMarkSelected) }),
                    state.changelogUrl?.let {
                        MenuEntry(changelogRow(), onClick = { viewModel.setEvent(Event.ChangelogSelected) })
                    },
                ),
            )
            state.couldNotOpen?.let { url ->
                Text(
                    text = stringResource(R.string.grnetlab_about_page_not_opened, url),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                Effect.Navigation.Pop -> navController.popBackStack()
                is Effect.Navigation.SwitchScreen -> navController.navigate(effect.screenRoute) {
                    launchSingleTop = true // two quick taps open it once
                }
                is Effect.OpenPage -> if (!context.tryOpenUrl(effect.url.toUri())) {
                    viewModel.setEvent(Event.PageNotOpened(effect.url))
                }
            }
        }
    }
}

@Composable
private fun trustMarkRow() = menuRowData(
    id = "trustMark",
    title = stringResource(R.string.grnetlab_about_trust_mark),
    note = stringResource(R.string.grnetlab_about_trust_mark_note),
    icon = AppIcons.Verified,
)

@Composable
private fun changelogRow() = menuRowData(
    id = "changelog",
    title = stringResource(UpstreamR.string.settings_screen_option_changelog),
    note = stringResource(R.string.grnetlab_about_changelog_note),
    icon = AppIcons.OpenInBrowser,
)
