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

package gr.grnet.eudiwallet.setup.navigation

import eu.europa.ec.commonfeature.config.TrustMarkMode
import eu.europa.ec.commonfeature.config.TrustMarkUiConfig
import eu.europa.ec.commonfeature.model.PinFlow
import eu.europa.ec.uilogic.navigation.CommonScreens
import eu.europa.ec.uilogic.navigation.helper.generateComposableArguments
import eu.europa.ec.uilogic.navigation.helper.generateComposableNavigationLink
import eu.europa.ec.uilogic.serializer.UiSerializer

/** Upstream's "Change PIN", as its own menu opens it (`DashboardViewModel`). */
internal fun changePinRoute(): String = generateComposableNavigationLink(
    screen = CommonScreens.QuickPin,
    arguments = generateComposableArguments(mapOf("pinFlow" to PinFlow.UPDATE)),
)

/** Upstream's page of the EU's Trust Mark, as its own menu opens it (`DashboardViewModel`). */
internal fun trustMarkRoute(serializer: UiSerializer): String = generateComposableNavigationLink(
    screen = CommonScreens.TrustMark,
    arguments = generateComposableArguments(
        mapOf(
            TrustMarkUiConfig.serializedKeyName to serializer.toBase64(
                model = TrustMarkUiConfig(mode = TrustMarkMode.About),
                parser = TrustMarkUiConfig.Parser,
            ).orEmpty(),
        ),
    ),
)
