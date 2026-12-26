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

package gr.grnet.eudiwallet.setup.router

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import gr.grnet.eudiwallet.setup.navigation.GRNETLAB_SETUP_GRAPH
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import gr.grnet.eudiwallet.setup.ui.about.AboutScreen
import gr.grnet.eudiwallet.setup.ui.advanced.AdvancedScreen
import gr.grnet.eudiwallet.setup.ui.blocked.ProfileBlockedScreen
import gr.grnet.eudiwallet.setup.ui.diagnostics.DiagnosticsScreen
import gr.grnet.eudiwallet.setup.ui.language.LanguageScreen
import gr.grnet.eudiwallet.setup.ui.notifications.NotificationsScreen
import gr.grnet.eudiwallet.setup.ui.profiles.ProfilesScreen
import org.koin.androidx.compose.koinViewModel

/** Our screens' navigation graph, as upstream's feature graphs are made (`featureStartupGraph`). */
fun NavGraphBuilder.grnetlabSetupGraph(navController: NavController) {
    navigation(
        startDestination = GrnetlabScreens.Profiles.screenRoute,
        route = GRNETLAB_SETUP_GRAPH,
    ) {
        composable(route = GrnetlabScreens.Profiles.screenRoute) {
            ProfilesScreen(navController, koinViewModel())
        }
        composable(route = GrnetlabScreens.About.screenRoute) {
            AboutScreen(navController, koinViewModel())
        }
        composable(route = GrnetlabScreens.Notifications.screenRoute) {
            NotificationsScreen(navController, koinViewModel())
        }
        composable(route = GrnetlabScreens.Language.screenRoute) {
            LanguageScreen(navController, koinViewModel())
        }
        composable(route = GrnetlabScreens.Advanced.screenRoute) {
            AdvancedScreen(navController, koinViewModel())
        }
        composable(route = GrnetlabScreens.Diagnostics.screenRoute) {
            DiagnosticsScreen(navController, koinViewModel())
        }
        composable(route = GrnetlabScreens.ProfileBlocked.screenRoute) {
            ProfileBlockedScreen(koinViewModel())
        }
    }
}
