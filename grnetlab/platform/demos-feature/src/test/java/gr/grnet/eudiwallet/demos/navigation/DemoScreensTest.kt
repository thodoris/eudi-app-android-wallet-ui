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
import eu.europa.ec.uilogic.serializer.UiSerializerImpl
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** With Robolectric: upstream's serializer uses Android's Base64. */
@RunWith(RobolectricTestRunner::class)
class DemoScreensTest {
    private val serializer = UiSerializerImpl()

    @Test
    fun `a demo's screen takes its id`() {
        assertEquals(DemoScreens.One.screenRoute, demoRoute("{demoId}"))
    }

    /** Upstream's route, argument and configuration, which we fill in: a port that changes them fails here. */
    @Test
    fun `upstream's list of documents opens with one type only`() {
        val (screen, payload) = addDocumentRoute("licence", serializer).split("?issuanceConfig=")

        assertEquals(IssuanceScreens.AddDocument.screenRoute, "$screen?issuanceConfig={issuanceConfig}")
        assertEquals(
            IssuanceUiConfig(flowType = IssuanceFlowType.ExtraDocument(formatType = "licence")),
            serializer.fromBase64(payload, IssuanceUiConfig::class.java, IssuanceUiConfig.Parser),
        )
    }
}
