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

package gr.grnet.eudiwallet.demos.router

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import gr.grnet.eudiwallet.demos.navigation.DEMO_ID
import gr.grnet.eudiwallet.demos.navigation.DemoScreens
import gr.grnet.eudiwallet.demos.navigation.GRNETLAB_DEMOS_GRAPH
import gr.grnet.eudiwallet.demos.ui.demo.DemoScreen
import gr.grnet.eudiwallet.demos.ui.demos.DemosScreen
import org.koin.androidx.compose.koinViewModel

/** The navigation graph of the demos. */
fun NavGraphBuilder.grnetlabDemosGraph(navController: NavController) {
    navigation(
        startDestination = DemoScreens.All.screenRoute,
        route = GRNETLAB_DEMOS_GRAPH,
    ) {
        composable(route = DemoScreens.All.screenRoute) {
            DemosScreen(navController, koinViewModel())
        }
        composable(
            route = DemoScreens.One.screenRoute,
            arguments = listOf(navArgument(DEMO_ID) { type = NavType.StringType }),
        ) { entry ->
            DemoScreen(
                navController = navController,
                viewModel = koinViewModel(),
                demoId = entry.arguments?.getString(DEMO_ID).orEmpty(),
            )
        }
    }
}
