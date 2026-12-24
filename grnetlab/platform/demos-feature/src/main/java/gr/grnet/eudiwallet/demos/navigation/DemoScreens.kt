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

package gr.grnet.eudiwallet.demos.navigation

import eu.europa.ec.commonfeature.config.IssuanceFlowType
import eu.europa.ec.commonfeature.config.IssuanceUiConfig
import eu.europa.ec.uilogic.navigation.IssuanceScreens
import eu.europa.ec.uilogic.navigation.Screen
import eu.europa.ec.uilogic.navigation.helper.generateComposableArguments
import eu.europa.ec.uilogic.navigation.helper.generateComposableNavigationLink
import eu.europa.ec.uilogic.serializer.UiSerializer

/** The argument of [DemoScreens.One]: the demo's id. */
internal const val DEMO_ID = "demoId"

/** The demos' screens, in upstream's route type. */
sealed class DemoScreens {
    data object All : Screen(name = "GRNETLAB_DEMOS")

    data object One : Screen(name = "GRNETLAB_DEMO", parameters = "?$DEMO_ID={$DEMO_ID}")
}

/** The route of these screens' navigation graph, added after upstream's by hook H4. */
const val GRNETLAB_DEMOS_GRAPH = "GRNETLAB_DEMOS_GRAPH"

internal fun demoRoute(id: String): String = route(DemoScreens.One, DEMO_ID, id)

/** Upstream's "Add document" as its documents screen opens it, with the documents of [type] only. */
internal fun addDocumentRoute(type: String, serializer: UiSerializer): String = route(
    screen = IssuanceScreens.AddDocument,
    argument = IssuanceUiConfig.serializedKeyName,
    value = serializer.toBase64(
        model = IssuanceUiConfig(flowType = IssuanceFlowType.ExtraDocument(formatType = type)),
        parser = IssuanceUiConfig.Parser,
    ).orEmpty(),
)

private fun route(screen: Screen, argument: String, value: String): String =
    generateComposableNavigationLink(screen, generateComposableArguments(mapOf(argument to value)))
