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

import eu.europa.ec.corelogic.config.DocumentIssuanceConfig
import eu.europa.ec.corelogic.config.ReIssuanceRule
import eu.europa.ec.corelogic.config.ReaderAuthenticationEnforcement
import eu.europa.ec.corelogic.config.VciConfig
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.corelogic.model.DocumentIdentifier
import eu.europa.ec.eudi.openid4vci.CredentialResponseEncryptionPolicy
import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.eudi.wallet.document.CreateDocumentSettings.CredentialPolicy
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.AddressMoves
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.Issuer
import gr.grnet.eudiwallet.profile.IssuersChoice
import gr.grnet.eudiwallet.profile.PidUseChoice
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.profile.PushedRequestsChoice
import gr.grnet.eudiwallet.profile.ResponseEncryptionChoice
import gr.grnet.eudiwallet.profile.TrustChoice
import gr.grnet.eudiwallet.profile.WalletProviderHostChoice
import gr.grnet.eudiwallet.profile.wallet.WalletFiles
import gr.grnet.eudiwallet.trust.CaCertificate
import gr.grnet.eudiwallet.trust.TrustSettings
import gr.grnet.eudiwallet.trust.UntrustedIssuer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mockingDetails
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.spy
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.multipaz.storage.android.AndroidStorage
import java.io.File
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class ProfileWalletCoreConfigTest {
    private val settings = WalletCoreConfig::class.java.methods.filter { it.parameterCount == 0 }

    /** The names of upstream's settings that [active]'s configuration read from [upstream]. */
    private fun readFromUpstream(active: ActiveProfile, upstream: WalletCoreConfig = mock()): Set<String> {
        val config = ProfileWalletCoreConfig(upstream, active) { throw it }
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
        val config = ProfileWalletCoreConfig(upstream(), active(issuers = bothMoved)) { throw it }

        assertEquals(
            listOf(issuer("https://dev.a", order = 0), issuer("https://dev.b", order = 1)),
            config.issuersConfig,
        )
    }

    @Test
    fun `moves that leave one of upstream's issuers unmoved fail when the issuers are read`() {
        val onlyA = IssuersChoice.Moved(AddressMoves(mapOf("https://a" to "https://dev.a")))
        val config = ProfileWalletCoreConfig(upstream(), active(issuers = onlyA)) { throw it }

        val error = assertThrows(IllegalArgumentException::class.java) { config.issuersConfig }

        assertTrue(error.message, "No move for: https://b." in error.message.orEmpty())
    }

    @Test
    fun `replaced issuers get upstream's settings, in the profile's order, with logos of their own`() {
        val replaced =
            IssuersChoice.Replace(listOf(Issuer("https://pilot.example/issuer"), Issuer("https://other.example")))
        val config = ProfileWalletCoreConfig(upstream(), active(issuers = replaced)) { throw it }

        assertEquals(
            listOf(
                VciConfig(issuerUrl = "https://pilot.example/issuer", config = openId4VciConfig, order = 0),
                VciConfig(issuerUrl = "https://other.example", config = openId4VciConfig, order = 1),
            ),
            config.issuersConfig,
        )
    }

    @Test
    fun `pushed requests are only 'if supported' where the profile says so, also when upstream requires them`() {
        val required = OpenId4VciManager.Config(
            clientAuthenticationType = OpenId4VciManager.ClientAuthenticationType.None("client"),
            authFlowRedirectionURI = "app://return",
            parUsage = OpenId4VciManager.Config.ParUsage.REQUIRED,
        )
        val upstream = mock<WalletCoreConfig> {
            on { issuersConfig } doReturn listOf(VciConfig("https://a", required, order = 0))
        }
        val replaced = IssuersChoice.Replace(
            listOf(Issuer("https://pilot.example"), Issuer("https://other.example", PushedRequestsChoice.IfSupported)),
        )

        val issuers = ProfileWalletCoreConfig(upstream, active(issuers = replaced)) { throw it }.issuersConfig

        assertEquals(
            listOf(required, required.copy(parUsage = OpenId4VciManager.Config.ParUsage.IF_SUPPORTED)),
            issuers.map { it.config },
        )
    }

    @Test
    fun `an unencrypted answer is taken only where the profile says so, and nothing else of the setting changes`() {
        val required = OpenId4VciManager.Config(
            clientAuthenticationType = OpenId4VciManager.ClientAuthenticationType.None("client"),
            authFlowRedirectionURI = "app://return",
            parUsage = OpenId4VciManager.Config.ParUsage.REQUIRED,
        )
        val encryption = required.responseEncryptionConfig
        val upstream = mock<WalletCoreConfig> {
            on { issuersConfig } doReturn listOf(VciConfig("https://a", required, order = 0))
        }
        val replaced = IssuersChoice.Replace(
            listOf(
                Issuer("https://pilot.example"),
                Issuer("https://other.example", responseEncryption = ResponseEncryptionChoice.IfSupported),
                Issuer(
                    "https://both.example",
                    pushedRequests = PushedRequestsChoice.IfSupported,
                    responseEncryption = ResponseEncryptionChoice.IfSupported,
                ),
            ),
        )

        val issuers = ProfileWalletCoreConfig(upstream, active(issuers = replaced)) { throw it }.issuersConfig

        assertEquals(CredentialResponseEncryptionPolicy.REQUIRED, encryption.credentialResponseEncryptionPolicy)
        val ifSupported = encryption.copy(
            credentialResponseEncryptionPolicy = CredentialResponseEncryptionPolicy.SUPPORTED,
        )
        assertEquals(
            listOf(
                required,
                required.copy(responseEncryptionConfig = ifSupported),
                required.copy(
                    parUsage = OpenId4VciManager.Config.ParUsage.IF_SUPPORTED,
                    responseEncryptionConfig = ifSupported,
                ),
            ),
            issuers.map { it.config },
        )
    }

    private val trustNobody = TrustSettings(
        issuerCas = emptyMap(),
        accessCas = emptyList(),
        registrationCas = emptyList(),
        rules = emptyList(),
        unlisted = UntrustedIssuer.REFUSE,
    )

    private fun profileWith(
        trust: TrustChoice = TrustChoice.Inherit,
        pidUse: PidUseChoice = PidUseChoice.Inherit,
    ) = ActiveProfile.Known(Profile(ProfileId("test"), "Test", trust = trust, pidUse = pidUse))

    @Test
    fun `a profile's trust is written once on upstream's shared instance`() {
        val shared = spy(EudiWalletConfig())
        val upstream = mock<WalletCoreConfig> {
            on { config } doReturn shared
            on { readerAuthenticationEnforcement } doReturn ReaderAuthenticationEnforcement.ENFORCE_IF_PRESENT
        }
        val config = ProfileWalletCoreConfig(upstream, profileWith(TrustChoice.Replace(trustNobody))) { throw it }

        repeat(2) { assertSame(shared, config.config) }

        verify(shared).configureEtsiTrust(any())
        verify(shared).configureIssuerTrust(any())
        verify(shared).configureReaderAuthentication(any())
    }

    @Test
    fun `a wallet with files of its own keeps documents and issuance records there, once, on upstream's instance`() {
        val files = WalletFiles(File("/own/documents"), File("/own/issuance"), File("/own/database"))
        val issuance = OpenId4VciManager.Config(
            clientAuthenticationType = OpenId4VciManager.ClientAuthenticationType.None("client"),
            authFlowRedirectionURI = "app://return",
        )
        val shared = spy(EudiWalletConfig())
        val upstream = mock<WalletCoreConfig> {
            on { config } doReturn shared
            on { issuersConfig } doReturn listOf(VciConfig("https://a", issuance, order = 0))
        }
        val config = ProfileWalletCoreConfig(upstream, profileWith(), ownFiles = files) { throw it }

        repeat(2) { assertSame(shared, config.config) }

        assertEquals("/own/documents", shared.documentsStoragePath)
        assertEquals(EudiWalletConfig.DEFAULT_DOCUMENT_MANAGER_IDENTIFIER, shared.documentManagerIdentifier)
        val kept = checkNotNull(shared.openId4VciConfig)
        assertTrue(kept.issuanceMetadataStorage is AndroidStorage)
        assertEquals(issuance, kept.copy(issuanceMetadataStorage = null))
        verify(shared).configureDocumentManager("/own/documents")
    }

    @Test
    fun `without trust of its own a profile leaves upstream's instance as it is`() {
        val shared = spy(EudiWalletConfig())
        val upstream = mock<WalletCoreConfig> { on { config } doReturn shared }

        listOf(profileWith(), ActiveProfile.Unknown(ProfileId("gone"))).forEach { active ->
            assertSame(shared, ProfileWalletCoreConfig(upstream, active) { throw it }.config)
        }

        verifyNoInteractions(shared)
    }

    @Test
    fun `a CA certificate that cannot be read is reported and stops nothing`() {
        val broken = CaCertificate(label = "the broken CA", pem = "nothing", sha256 = "none")
        val trust = TrustChoice.Replace(trustNobody.copy(accessCas = listOf(broken)))
        val shared = EudiWalletConfig()
        val upstream = mock<WalletCoreConfig> {
            on { config } doReturn shared
            on { readerAuthenticationEnforcement } doReturn ReaderAuthenticationEnforcement.ENFORCE_IF_PRESENT
        }
        val reported = mutableListOf<String>()

        val config = ProfileWalletCoreConfig(upstream, profileWith(trust)) { reported += it.message.orEmpty() }

        assertSame(shared, config.config)
        assertEquals(listOf("the broken CA: not one certificate in PEM form"), reported)
    }

    @Test
    fun `reusable PIDs follow upstream's default policy, and other documents keep theirs`() {
        val once = CredentialPolicy.OnceOnly(numberOfCredentials = 10, reissueTriggerUnused = 2)
        val other = DocumentIdentifier.OTHER("other")
        val issuance = DocumentIssuanceConfig(
            defaultPolicy = CredentialPolicy.RotatingBatch(
                numberOfCredentials = 1,
                reissueTriggerLifetimeLeft = 24.hours,
            ),
            documentSpecificPolicies = mapOf(
                DocumentIdentifier.MdocPid to once,
                DocumentIdentifier.SdJwtPid to once,
                other to once,
            ),
            reissuanceRule = ReIssuanceRule(backgroundInterval = 15.minutes),
        )
        val upstream = mock<WalletCoreConfig> { on { documentIssuanceConfig } doReturn issuance }
        fun under(pidUse: PidUseChoice) =
            ProfileWalletCoreConfig(upstream, profileWith(pidUse = pidUse)) { throw it }.documentIssuanceConfig

        assertSame(issuance, under(PidUseChoice.Inherit))
        assertEquals(
            issuance.copy(documentSpecificPolicies = mapOf(other to once)),
            under(PidUseChoice.Reusable),
        )
    }

    @Test
    fun `a replaced wallet provider host is the profile's`() {
        val replaced = WalletProviderHostChoice.Replace("https://dev.provider")
        val config = ProfileWalletCoreConfig(upstream(), active(walletProviderHost = replaced)) { throw it }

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
