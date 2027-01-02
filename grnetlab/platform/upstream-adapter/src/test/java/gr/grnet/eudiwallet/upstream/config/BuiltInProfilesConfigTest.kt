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
import eu.europa.ec.businesslogic.di.provideConfigLogic
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.corelogic.di.provideWalletCoreConfig
import eu.europa.ec.corelogic.provider.RegistrationCheckProvider
import eu.europa.ec.eudi.rqes.core.RqesSigningLogger
import eu.europa.ec.eudi.wallet.EudiWalletConfig
import eu.europa.ec.resourceslogic.provider.ResourceProviderImpl
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mockingDetails
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.lang.reflect.InvocationTargetException

/**
 * Each built-in profile's final configuration, on upstream's configuration of this build (its
 * demo flavour, made as upstream's module makes it). A profile whose moves no longer match
 * upstream's fails here, in CI, instead of at every start on a phone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BuiltInProfilesConfigTest {
    private val upstreamApp = provideConfigLogic(RuntimeEnvironment.getApplication(), mock<RqesSigningLogger>())

    private val upstream = newUpstream()

    /** A profile may change the one instance that upstream's configuration holds, so each gets its own. */
    private fun newUpstream() = provideWalletCoreConfig(
        configLogic = upstreamApp,
        registrationCheckProvider = RegistrationCheckOff(),
        resourceProvider = ResourceProviderImpl(RuntimeEnvironment.getApplication()),
    )

    private val settings = WalletCoreConfig::class.java.methods.filter { it.parameterCount == 0 }

    private fun signingServicesOf(profile: Profile) =
        ProfileConfigLogic(upstreamApp, ActiveProfile.Known(profile)).rqesConfig.qtsps.map { it.endpoint.toString() }

    private fun configOf(profile: Profile, base: WalletCoreConfig = upstream) =
        ProfileWalletCoreConfig(base, ActiveProfile.Known(profile)) { throw it }

    @Test
    fun `every built-in profile's configuration can be read in full`() {
        BuiltInProfiles.ALL.forEach { profile ->
            val config = configOf(profile, newUpstream())
            signingServicesOf(profile)
            settings.forEach { setting ->
                try {
                    setting.invoke(config)
                } catch (error: InvocationTargetException) {
                    throw AssertionError("${profile.name}: ${setting.name} cannot be read", error)
                }
            }
        }
    }

    @Test
    fun `upstream's issuers have the same settings, which a profile's own issuers take`() {
        assertEquals(1, upstream.issuersConfig.map { it.config }.distinct().size)
    }

    /** WalletFolder names the home wallet's files by wallet-core's defaults. */
    @Test
    fun `upstream names no files for the documents and the issuance records`() {
        assertNull(upstream.config.documentsStoragePath)
        assertEquals(EudiWalletConfig.DEFAULT_DOCUMENT_MANAGER_IDENTIFIER, upstream.config.documentManagerIdentifier)
        assertNull(upstream.config.openId4VciConfig)
        assertEquals(emptyList<Any>(), upstream.issuersConfig.mapNotNull { it.config.issuanceMetadataStorage })
    }

    /**
     * wallet-core takes no empty list of these CAs, so a profile that trusts no provider of
     * registration certificates cannot clear one that upstream names (trustOnly). It keeps them to
     * itself, hence the fields.
     */
    @Test
    fun `upstream names no CAs for registration certificates, which a profile's own trust would keep`() {
        listOf("issuerRegistrationTrustedCertificates", "wrpRegistrationTrustedCertificates").forEach { name ->
            val field = EudiWalletConfig::class.java.getDeclaredField(name).apply { isAccessible = true }
            assertNull(name, field.get(upstream.config))
        }
    }

    @Test
    fun `Upstream demo uses upstream's issuers, wallet provider and signing service`() {
        val config = configOf(BuiltInProfiles.UPSTREAM_DEMO)

        assertEquals(
            listOf("https://issuer.eudiw.dev", "https://issuer-backend.eudiw.dev"),
            config.issuersConfig.sortedBy { it.order }.map { it.issuerUrl },
        )
        assertEquals("https://wallet-provider.eudiw.dev", config.walletProviderHost)
        assertEquals(
            listOf("https://walletcentric.signer.eudiw.dev/csc/v2"),
            signingServicesOf(BuiltInProfiles.UPSTREAM_DEMO),
        )
    }

    @Test
    fun `Upstream dev uses upstream dev's issuers, wallet provider and signing service`() {
        val config = configOf(BuiltInProfiles.UPSTREAM_DEV)

        assertEquals(
            listOf("https://ec.dev.issuer.eudiw.dev", "https://dev.issuer-backend.eudiw.dev"),
            config.issuersConfig.sortedBy { it.order }.map { it.issuerUrl },
        )
        assertEquals("https://dev.wallet-provider.eudiw.dev", config.walletProviderHost)
        assertEquals(
            listOf("https://walletcentric.signer.dev.eudiw.dev/csc/v2"),
            signingServicesOf(BuiltInProfiles.UPSTREAM_DEV),
        )
    }

    @Test
    fun `Upstream dev takes every other setting from upstream, the trust block the same object`() {
        // A stand-in that answers with upstream's issuers records what the profile reads.
        val base = mock<WalletCoreConfig> { on { issuersConfig } doReturn upstream.issuersConfig }
        val config = configOf(BuiltInProfiles.UPSTREAM_DEV, base)

        settings.forEach { it.invoke(config) }

        assertEquals(
            settings.map { it.name }.toSet() - "getWalletProviderHost",
            mockingDetails(base).invocations.map { it.method.name }.toSet(),
        )
        assertSame(upstream.config, configOf(BuiltInProfiles.UPSTREAM_DEV).config)
    }

    /**
     * Upstream's configuration reads this while it builds (a suspend call a plain mock answers
     * with null); on or off, the addresses are the same.
     */
    private class RegistrationCheckOff : RegistrationCheckProvider {
        override suspend fun isEnabled(): Boolean = false

        override suspend fun setEnabled(enabled: Boolean) = Unit
    }
}
