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

package gr.grnet.eudiwallet.app

import android.app.Application
import androidx.navigation.NavHostController
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.createGraph
import gr.grnet.eudiwallet.demos.WalletScreen
import gr.grnet.eudiwallet.demos.navigation.DemoScreens
import gr.grnet.eudiwallet.knowndata.navigation.KnownDataScreens
import gr.grnet.eudiwallet.setup.navigation.GRNETLAB_SETUP_GRAPH
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Hook H4: MainActivity adds each contribution's graphs to upstream's. The menu and Settings
 * navigate to our screens and to each tool, and the splash to the blocking screen;
 * a route missing from the graph ours adds crashes the app there, under an unknown profile at every
 * start.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class GrnetlabGraphsTest {
    private val navController = NavHostController(RuntimeEnvironment.getApplication())

    @Before
    fun before() {
        navController.navigatorProvider.addNavigator(ComposeNavigator())
        navController.graph = navController.createGraph(startDestination = GRNETLAB_SETUP_GRAPH) {
            with(GrnetlabContribution()) { graphs(navController) }
        }
    }

    @Test
    fun theRoutesOfOurPlatformScreensLeadToThem() {
        listOf(
            GrnetlabScreens.Profiles,
            GrnetlabScreens.About,
            GrnetlabScreens.Notifications,
            GrnetlabScreens.Language,
            GrnetlabScreens.Advanced,
            GrnetlabScreens.Diagnostics,
        ).forEach { screen ->
            navController.navigate(screen.screenRoute)

            assertEquals(screen.screenRoute, navController.currentDestination?.route)
        }
    }

    @Test
    fun everyToolsRouteLeadsToAScreen() {
        val tools = buildTools.tools
        assertEquals(
            listOf(KnownDataScreens.LatestExplanation, KnownDataScreens.Parties, DemoScreens.All)
                .map { it.screenRoute },
            tools.map { it.route },
        )

        tools.forEach { tool ->
            navController.navigate(tool.route)

            assertEquals(tool.route, navController.currentDestination?.route)
        }
    }

    @Test
    fun aPartysRouteLeadsToItsScreen() {
        navController.navigate("GRNETLAB_KNOWN_DATA_PARTY?sharingId=one")

        assertEquals(KnownDataScreens.Party.screenRoute, navController.currentDestination?.route)
    }

    @Test
    fun theRequestsAndEachExplanationHaveTheirScreens() {
        navController.navigate(KnownDataScreens.Requests.screenRoute)
        assertEquals(KnownDataScreens.Requests.screenRoute, navController.currentDestination?.route)

        navController.navigate("GRNETLAB_EXPLANATION?requestId=one")
        assertEquals(KnownDataScreens.Explanation.screenRoute, navController.currentDestination?.route)
    }

    @Test
    fun aDemoHasItsScreenAndEachScreenItLeadsToExists() {
        navController.navigate("GRNETLAB_DEMO?demoId=say-no")
        assertEquals(DemoScreens.One.screenRoute, navController.currentDestination?.route)

        val routes = WalletScreen.entries.map { demoLinks.linkTo(it).route } + demoLinks.profilesRoute
        routes.forEach { route ->
            navController.navigate(route)

            assertEquals(route, navController.currentDestination?.route)
        }
    }

    @Test
    fun theBlockingRouteLeadsToTheBlockingScreen() {
        navController.navigate(GrnetlabScreens.ProfileBlocked.screenRoute)

        assertEquals(GrnetlabScreens.ProfileBlocked.screenRoute, navController.currentDestination?.route)
    }
}
