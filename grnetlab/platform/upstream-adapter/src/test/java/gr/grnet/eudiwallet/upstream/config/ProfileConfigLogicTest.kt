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

package gr.grnet.eudiwallet.upstream.config

import android.app.Application
import android.net.Uri
import eu.europa.ec.businesslogic.config.ConfigLogic
import eu.europa.ec.eudi.rqes.HashAlgorithmOID
import eu.europa.ec.eudi.rqesui.infrastructure.config.EudiRQESUiConfig
import eu.europa.ec.eudi.rqesui.infrastructure.config.data.QtspData
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.AddressMoves
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.profile.SigningServiceChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mockingDetails
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.URI

// Robolectric: a signing service's endpoint is an android.net.Uri.
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ProfileConfigLogicTest {
    private fun service(endpoint: String) = QtspData(
        name = "Signer",
        endpoint = Uri.parse(endpoint),
        tsaUrl = "https://tsa",
        clientId = "client",
        clientSecret = "",
        authFlowRedirectionURI = URI.create("rqes://oauth"),
        hashAlgorithm = HashAlgorithmOID.SHA_256,
    )

    private val upstreamServices = listOf(service("https://a/csc/v2"), service("https://b/csc/v2"))
    private val upstreamRqes = mock<EudiRQESUiConfig> { on { qtsps } doReturn upstreamServices }
    private val upstream = mock<ConfigLogic> { on { rqesConfig } doReturn upstreamRqes }

    private fun active(signingService: SigningServiceChoice) =
        ActiveProfile.Known(Profile(ProfileId("test"), "Test", signingService = signingService))

    private val bothMoved = SigningServiceChoice.Moved(
        AddressMoves(mapOf("https://a/csc/v2" to "https://dev.a/csc/v2", "https://b/csc/v2" to "https://dev.b/csc/v2")),
    )

    private fun getters(type: Class<*>) = type.methods.filter { it.parameterCount == 0 }

    @Test
    fun `Upstream demo and an unknown profile use upstream's signing configuration itself`() {
        val demo = ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO)
        val unknown = ActiveProfile.Unknown(ProfileId("gone"))

        assertSame(upstreamRqes, ProfileConfigLogic(upstream, demo).rqesConfig)
        assertSame(upstreamRqes, ProfileConfigLogic(upstream, unknown).rqesConfig)
    }

    @Test
    fun `moved services keep every other field of upstream's, in its order`() {
        val services = ProfileConfigLogic(upstream, active(bothMoved)).rqesConfig.qtsps

        assertEquals(listOf(service("https://dev.a/csc/v2"), service("https://dev.b/csc/v2")), services)
    }

    @Test
    fun `moves that leave one of upstream's services unmoved fail when the services are read`() {
        val onlyA = SigningServiceChoice.Moved(AddressMoves(mapOf("https://a/csc/v2" to "https://dev.a/csc/v2")))
        val rqes = ProfileConfigLogic(upstream, active(onlyA)).rqesConfig

        val error = assertThrows(IllegalArgumentException::class.java) { rqes.qtsps }

        assertTrue(error.message, "No move for: https://b/csc/v2." in error.message.orEmpty())
    }

    @Test
    fun `a profile that moves the services takes every other setting from upstream`() {
        val config = ProfileConfigLogic(upstream, active(bothMoved))
        getters(ConfigLogic::class.java).forEach { it.invoke(config) }
        val rqes = config.rqesConfig
        getters(EudiRQESUiConfig::class.java).forEach { it.invoke(rqes) }

        assertEquals(
            getters(ConfigLogic::class.java).map { it.name }.toSet(),
            mockingDetails(upstream).invocations.map { it.method.name }.toSet(),
        )
        assertEquals(
            getters(EudiRQESUiConfig::class.java).map { it.name }.toSet(),
            mockingDetails(upstreamRqes).invocations.map { it.method.name }.toSet(),
        )
    }

    @Test
    fun `upstream's settings are the reviewed ones`() {
        assertEquals(REVIEWED_CONFIG_LOGIC, getters(ConfigLogic::class.java).map { it.name }.toSortedSet())
        assertEquals(REVIEWED_RQES, getters(EudiRQESUiConfig::class.java).map { it.name }.toSortedSet())
    }

    private companion object {
        /**
         * Upstream's ConfigLogic settings and the signing library's EudiRQESUiConfig settings,
         * reviewed for ProfileConfigLogic. A setting either adds fails here with its name: decide
         * whether a profile may replace it, then add it here.
         */
        val REVIEWED_CONFIG_LOGIC = sortedSetOf(
            "getAppBuildType",
            "getAppFlavor",
            "getAppVersion",
            "getChangelogUrl",
            "getForcePidActivation",
            "getRqesConfig",
        )
        val REVIEWED_RQES = sortedSetOf(
            "getDocumentRetrievalConfig",
            "getPrintLogs",
            "getQtsps",
            "getSigningLogger",
            "getThemeManager",
            "getTranslations",
        )
    }
}
