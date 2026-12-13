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

import eu.europa.ec.corelogic.config.VciConfig
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.AddressMoves
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.IssuersChoice
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.profile.WalletProviderHostChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mockingDetails
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class ProfileWalletCoreConfigTest {
    private val settings = WalletCoreConfig::class.java.methods.filter { it.parameterCount == 0 }

    /** The names of upstream's settings that [active]'s configuration read from [upstream]. */
    private fun readFromUpstream(active: ActiveProfile, upstream: WalletCoreConfig = mock()): Set<String> {
        val config = ProfileWalletCoreConfig(upstream, active)
        settings.forEach { it.invoke(config) }
        return mockingDetails(upstream).invocations.map { it.method.name }.toSet()
    }

    @Test
    fun `Upstream demo takes every setting from upstream`() {
        assertEquals(
            settings.map { it.name }.toSet(),
            readFromUpstream(ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO)),
        )
    }

    @Test
    fun `an unknown profile replaces no setting`() {
        assertEquals(
            settings.map { it.name }.toSet(),
            readFromUpstream(ActiveProfile.Unknown(ProfileId("gone"))),
        )
    }

    private val openId4VciConfig = mock<OpenId4VciManager.Config>()

    private fun issuer(url: String, order: Int) =
        VciConfig(issuerUrl = url, config = openId4VciConfig, order = order, logoOrigins = listOf("https://logos"))

    private val upstreamIssuers = listOf(issuer("https://a", order = 0), issuer("https://b", order = 1))

    private fun upstream(): WalletCoreConfig = mock {
        on { issuersConfig } doReturn upstreamIssuers
        on { walletProviderHost } doReturn "https://provider"
    }

    private fun active(
        issuers: IssuersChoice = IssuersChoice.Inherit,
        walletProviderHost: WalletProviderHostChoice = WalletProviderHostChoice.Inherit,
    ) = ActiveProfile.Known(Profile(ProfileId("test"), "Test", issuers, walletProviderHost))

    private val bothMoved = IssuersChoice.Moved(
        AddressMoves(mapOf("https://a" to "https://dev.a", "https://b" to "https://dev.b")),
    )

    @Test
    fun `moved issuers keep every other field of upstream's, in its order`() {
        val config = ProfileWalletCoreConfig(upstream(), active(issuers = bothMoved))

        assertEquals(
            listOf(issuer("https://dev.a", order = 0), issuer("https://dev.b", order = 1)),
            config.issuersConfig,
        )
    }

    @Test
    fun `moves that leave one of upstream's issuers unmoved fail when the issuers are read`() {
        val onlyA = IssuersChoice.Moved(AddressMoves(mapOf("https://a" to "https://dev.a")))
        val config = ProfileWalletCoreConfig(upstream(), active(issuers = onlyA))

        val error = assertThrows(IllegalArgumentException::class.java) { config.issuersConfig }

        assertTrue(error.message, "No move for: https://b." in error.message.orEmpty())
    }

    @Test
    fun `a replaced wallet provider host is the profile's`() {
        val replaced = WalletProviderHostChoice.Replace("https://dev.provider")
        val config = ProfileWalletCoreConfig(upstream(), active(walletProviderHost = replaced))

        assertEquals("https://dev.provider", config.walletProviderHost)
    }

    @Test
    fun `a profile that moves the issuers and replaces the host takes every other setting from upstream`() {
        val active = active(
            issuers = bothMoved,
            walletProviderHost = WalletProviderHostChoice.Replace("https://dev.provider"),
        )

        assertEquals(settings.map { it.name }.toSet() - "getWalletProviderHost", readFromUpstream(active, upstream()))
    }

    @Test
    fun `upstream's settings are the reviewed ones`() {
        // Kotlin adds a suffix after '-' to the JVM name of a Duration getter.
        assertEquals(REVIEWED, settings.map { it.name.substringBefore('-') }.toSortedSet())
    }

    private companion object {
        /**
         * Upstream's WalletCoreConfig settings, reviewed for ProfileWalletCoreConfig. A setting
         * upstream adds fails here with its name: decide whether a profile may replace it, then
         * add it here.
         */
        val REVIEWED = sortedSetOf(
            "getConfig",
            "getDeferredIssuanceConfig",
            "getDocumentCategories",
            "getDocumentIssuanceConfig",
            "getIssuersConfig",
            "getReaderAuthenticationEnforcement",
            "getRevocationInterval",
            "getTrustMarkSource",
            "getWalletProviderHost",
            "getWorkerStopTimeout",
            "isRegistrationCheckEnabled",
        )
    }
}
