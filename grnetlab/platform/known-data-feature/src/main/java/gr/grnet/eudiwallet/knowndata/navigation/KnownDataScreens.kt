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

package gr.grnet.eudiwallet.knowndata.navigation

import eu.europa.ec.uilogic.navigation.DashboardScreens
import eu.europa.ec.uilogic.navigation.Screen
import eu.europa.ec.uilogic.navigation.helper.generateComposableArguments
import eu.europa.ec.uilogic.navigation.helper.generateComposableNavigationLink

/** The argument of [KnownDataScreens.Party]: the id of one of the party's sharings. */
internal const val SHARING_ID = "sharingId"

/** The argument of [KnownDataScreens.Explanation]: the id of the request to explain. */
internal const val REQUEST_ID = "requestId"

/** The argument of upstream's details of a transaction. */
private const val TRANSACTION_ID = "transactionId"

/** The screens "What they know about me" and "Explain what just happened", in upstream's route type. */
sealed class KnownDataScreens {
    data object Parties : Screen(name = "GRNETLAB_KNOWN_DATA")

    data object Party : Screen(name = "GRNETLAB_KNOWN_DATA_PARTY", parameters = "?$SHARING_ID={$SHARING_ID}")

    /** The newest request for data, explained. */
    data object LatestExplanation : Screen(name = "GRNETLAB_LATEST_EXPLANATION")

    /** The requests for data, each leading to its [Explanation]. */
    data object Requests : Screen(name = "GRNETLAB_REQUESTS")

    data object Explanation : Screen(name = "GRNETLAB_EXPLANATION", parameters = "?$REQUEST_ID={$REQUEST_ID}")
}

/** The route of these screens' navigation graph, added after upstream's by hook H4. */
const val GRNETLAB_KNOWN_DATA_GRAPH = "GRNETLAB_KNOWN_DATA_GRAPH"

internal fun partyRoute(sharingId: String): String = route(KnownDataScreens.Party, SHARING_ID, sharingId)

internal fun explanationRoute(requestId: String): String =
    route(KnownDataScreens.Explanation, REQUEST_ID, requestId)

/** Upstream's details of one transaction, with the deletion request and the report. */
internal fun transactionRoute(transactionId: String): String =
    route(DashboardScreens.TransactionDetails, TRANSACTION_ID, transactionId)

private fun route(screen: Screen, argument: String, value: String): String =
    generateComposableNavigationLink(screen, generateComposableArguments(mapOf(argument to value)))
