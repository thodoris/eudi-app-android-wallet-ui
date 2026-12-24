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

package gr.grnet.eudiwallet.knowndata.router

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import gr.grnet.eudiwallet.knowndata.navigation.GRNETLAB_KNOWN_DATA_GRAPH
import gr.grnet.eudiwallet.knowndata.navigation.KnownDataScreens
import gr.grnet.eudiwallet.knowndata.navigation.REQUEST_ID
import gr.grnet.eudiwallet.knowndata.navigation.SHARING_ID
import gr.grnet.eudiwallet.knowndata.ui.explanation.ExplanationScreen
import gr.grnet.eudiwallet.knowndata.ui.parties.KnownPartiesScreen
import gr.grnet.eudiwallet.knowndata.ui.party.KnownPartyScreen
import gr.grnet.eudiwallet.knowndata.ui.requests.RequestsScreen
import org.koin.androidx.compose.koinViewModel

/** The navigation graph of "What they know about me" and "Explain what just happened". */
fun NavGraphBuilder.grnetlabKnownDataGraph(navController: NavController) {
    navigation(
        startDestination = KnownDataScreens.Parties.screenRoute,
        route = GRNETLAB_KNOWN_DATA_GRAPH,
    ) {
        composable(route = KnownDataScreens.Parties.screenRoute) {
            KnownPartiesScreen(navController, koinViewModel())
        }
        composable(
            route = KnownDataScreens.Party.screenRoute,
            arguments = listOf(navArgument(SHARING_ID) { type = NavType.StringType }),
        ) { entry ->
            KnownPartyScreen(
                navController = navController,
                viewModel = koinViewModel(),
                sharingId = entry.arguments?.getString(SHARING_ID).orEmpty(),
            )
        }
        composable(route = KnownDataScreens.LatestExplanation.screenRoute) {
            ExplanationScreen(navController, koinViewModel(), requestId = null)
        }
        composable(route = KnownDataScreens.Requests.screenRoute) {
            RequestsScreen(navController, koinViewModel())
        }
        composable(
            route = KnownDataScreens.Explanation.screenRoute,
            arguments = listOf(navArgument(REQUEST_ID) { type = NavType.StringType }),
        ) { entry ->
            ExplanationScreen(
                navController = navController,
                viewModel = koinViewModel(),
                requestId = entry.arguments?.getString(REQUEST_ID).orEmpty(),
            )
        }
    }
}
