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

package gr.grnet.eudiwallet.keyprotection.adapter.config

import eu.europa.ec.corelogic.config.VciConfig
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.eudi.wallet.document.KeyProtectionPolicy
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager
import eu.europa.ec.eudi.wallet.issue.openid4vci.dpop.DPopConfig
import gr.grnet.eudiwallet.keyprotection.KeyPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test
import org.mockito.Mockito.mockingDetails
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.multipaz.crypto.Algorithm
import org.multipaz.securearea.AndroidKeystoreCreateKeySettings
import org.multipaz.securearea.SecureArea
import kotlin.time.Duration.Companion.seconds

class KeyProtectionWalletCoreConfigTest {
    private var placement = KeyPlacement.TEE
    private val teeArea = mock<SecureArea>()
    private val settings = WalletCoreConfig::class.java.methods.filter { it.parameterCount == 0 }

    private fun upstreamConfig(strongBox: KeyProtectionPolicy) = EudiWalletConfig {
        configureDocumentKeyCreation(
            userAuthentication = KeyProtectionPolicy.Disabled,
            strongBox = strongBox,
            userAuthenticationTimeout = 30.seconds,
        )
    }

    private fun issuer(url: String, dpop: DPopConfig) = VciConfig(
        issuerUrl = url,
        config = OpenId4VciManager.Config(
            clientAuthenticationType = OpenId4VciManager.ClientAuthenticationType.AttestationBased("eudiw-abca"),
            authFlowRedirectionURI = "eudi-openid4ci://authorize",
            dpopConfig = dpop,
        ),
        order = 0,
    )

    private fun upstream(
        config: EudiWalletConfig = upstreamConfig(KeyProtectionPolicy.IfSupported),
        issuers: List<VciConfig> = emptyList(),
    ) = mock<WalletCoreConfig> {
        on { this.config } doReturn config
        on { issuersConfig } doReturn issuers
    }

    private fun keyProtected(upstream: WalletCoreConfig) =
        KeyProtectionWalletCoreConfig(upstream, placement = { placement }, teeDpopSecureArea = teeArea)

    @Test
    fun `on upstream's one shared instance, the TEE turns StrongBox off and upstream's placement turns it back on`() {
        val shared = upstreamConfig(KeyProtectionPolicy.IfSupported)
        val config = keyProtected(upstream(shared))

        assertSame(shared, config.config)
        assertEquals(KeyProtectionPolicy.Disabled, shared.strongBoxPolicy)
        assertEquals(KeyProtectionPolicy.Disabled, shared.userAuthenticationPolicy)
        assertEquals(30.seconds, shared.userAuthenticationTimeout)

        placement = KeyPlacement.UPSTREAM
        config.config

        assertEquals(KeyProtectionPolicy.IfSupported, shared.strongBoxPolicy)
        assertEquals(KeyProtectionPolicy.Disabled, shared.userAuthenticationPolicy)
        assertEquals(30.seconds, shared.userAuthenticationTimeout)
    }

    @Test
    fun `upstream's Required and Disabled stay, also for the TEE`() {
        listOf(KeyProtectionPolicy.Required, KeyProtectionPolicy.Disabled).forEach { policy ->
            val shared = upstreamConfig(policy)

            keyProtected(upstream(shared)).config

            assertEquals(policy, shared.strongBoxPolicy)
        }
    }

    @Test
    fun `for the TEE, only an issuer with wallet-core's default DPoP gets the TEE one, once per app`() {
        val default = issuer("https://a.example", DPopConfig.Default)
        val disabled = issuer("https://b.example", DPopConfig.Disabled)
        val custom = issuer("https://c.example", DPopConfig.Custom(mock(), { mock() }))
        val config = keyProtected(upstream(issuers = listOf(default, disabled, custom)))

        val issuers = config.issuersConfig

        val tee = issuers[0].config.dpopConfig as DPopConfig.Custom
        assertSame(teeArea, tee.secureArea)
        val teeSettings = tee.createKeySettingsBuilder(listOf(Algorithm.ESP256)) as AndroidKeystoreCreateKeySettings
        assertFalse(teeSettings.useStrongBox)
        assertEquals(default.copy(config = default.config.copy(dpopConfig = tee)), issuers[0])
        assertSame(disabled, issuers[1])
        assertSame(custom, issuers[2])
        assertSame(tee, config.issuersConfig[0].config.dpopConfig)
    }

    @Test
    fun `with upstream's placement the issuers are upstream's`() {
        placement = KeyPlacement.UPSTREAM
        val issuers = listOf(issuer("https://a.example", DPopConfig.Default))

        assertSame(issuers, keyProtected(upstream(issuers = issuers)).issuersConfig)
    }

    @Test
    fun `every setting is read from the layer under it`() {
        listOf(KeyPlacement.TEE, KeyPlacement.UPSTREAM).forEach { current ->
            placement = current
            val upstream = upstream()
            val config = keyProtected(upstream)

            settings.forEach { it.invoke(config) }

            assertEquals(
                "placement $current",
                settings.map { it.name }.toSet(),
                mockingDetails(upstream).invocations.map { it.method.name }.toSet(),
            )
        }
    }

    @Test
    fun `upstream's settings are the reviewed ones`() {
        // Kotlin adds a suffix after '-' to the JVM name of a Duration getter.
        assertEquals(REVIEWED, settings.map { it.name.substringBefore('-') }.toSortedSet())
    }

    private companion object {
        /**
         * Upstream's WalletCoreConfig settings, reviewed for KeyProtectionWalletCoreConfig. A setting
         * upstream adds fails here with its name: decide whether it creates keys, then add it here.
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
