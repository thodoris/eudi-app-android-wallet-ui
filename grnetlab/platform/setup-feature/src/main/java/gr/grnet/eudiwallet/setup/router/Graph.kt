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
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import gr.grnet.eudiwallet.setup.navigation.GRNETLAB_SETUP_GRAPH
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import gr.grnet.eudiwallet.setup.ui.blocked.ProfileBlockedScreen
import gr.grnet.eudiwallet.setup.ui.profileswitch.ProfileSwitchScreen
import gr.grnet.eudiwallet.setup.ui.setup.SetupScreen
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

/** Our screens' navigation graph, as upstream's feature graphs are made (`featureStartupGraph`). */
fun NavGraphBuilder.grnetlabSetupGraph(navController: NavController) {
    navigation(
        startDestination = GrnetlabScreens.Setup.screenRoute,
        route = GRNETLAB_SETUP_GRAPH,
    ) {
        composable(route = GrnetlabScreens.Setup.screenRoute) {
            SetupScreen(navController, koinViewModel())
        }
        composable(route = GrnetlabScreens.ProfileBlocked.screenRoute) {
            ProfileBlockedScreen(navController, koinViewModel())
        }
        composable(
            route = GrnetlabScreens.ProfileSwitch.screenRoute,
            arguments = listOf(
                navArgument(GrnetlabScreens.PROFILE_ID) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { entry ->
            ProfileSwitchScreen(
                navController,
                koinViewModel { parametersOf(entry.arguments?.getString(GrnetlabScreens.PROFILE_ID)) },
            )
        }
    }
}
