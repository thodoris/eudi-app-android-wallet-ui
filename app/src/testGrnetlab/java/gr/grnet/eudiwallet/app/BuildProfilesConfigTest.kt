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
import eu.europa.ec.corelogic.config.WalletCoreConfig
import eu.europa.ec.corelogic.model.DocumentIdentifier
import eu.europa.ec.eudi.openid4vci.CredentialResponseEncryptionPolicy
import eu.europa.ec.eudi.wallet.issue.openid4vci.OpenId4VciManager.ClientAuthenticationType
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.IssuersChoice
import gr.grnet.eudiwallet.profile.Profile
import gr.grnet.eudiwallet.profile.ResponseEncryptionChoice
import gr.grnet.eudiwallet.profile.WalletProviderHostChoice
import gr.grnet.eudiwallet.upstream.config.ProfileWalletCoreConfig
import gr.grnet.eudiwallet.webuild.WeBuildProfiles
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.InvocationTargetException

/**
 * The final wallet configuration of this build's profiles, on upstream's real one (T1). A mistake in
 * a profile's data, such as a certificate that cannot be read, fails here instead of on a phone.
 * The platform's own profiles have more tests beside them (BuiltInProfilesConfigTest).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BuildProfilesConfigTest {
    private fun configOf(profile: Profile): WalletCoreConfig =
        ProfileWalletCoreConfig(upstreamConfiguration(), ActiveProfile.Known(profile)) { throw it }

    @Test
    fun everyProfileOfThisBuildCanBeReadInFull() {
        val settings = WalletCoreConfig::class.java.methods.filter { it.parameterCount == 0 }
        buildProfiles.profiles.forEach { profile ->
            val config = configOf(profile)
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
    fun aWeBuildProfileUsesItsOwnIssuersAndWalletProvider() {
        WeBuildProfiles.ALL.forEach { profile ->
            val config = configOf(profile)

            assertEquals(
                profile.name,
                (profile.issuers as IssuersChoice.Replace).issuers.map { it.identifier },
                config.issuersConfig.sortedBy { it.order }.map { it.issuerUrl },
            )
            assertEquals(
                profile.name,
                (profile.walletProviderHost as WalletProviderHostChoice.Replace).host,
                config.walletProviderHost,
            )
        }
    }

    /**
     * GRNET's wallet provider signs its attestations for this client id, and an issuer compares the
     * two. The app takes it from upstream, so a port that changes upstream's fails here.
     */
    @Test
    fun aWeBuildProfileShowsIssuersTheClientIdThatGrnetsWalletProviderSignsFor() {
        WeBuildProfiles.ALL.forEach { profile ->
            configOf(profile).issuersConfig.forEach { issuer ->
                assertEquals(
                    "${profile.name}, ${issuer.issuerUrl}",
                    ClientAuthenticationType.AttestationBased(clientId = "eudiw-abca"),
                    issuer.config.clientAuthenticationType,
                )
            }
        }
    }

    /**
     * Upstream insists on encrypted answers, by wallet-core's default. When a port changes that, this
     * fails: the exceptions that issuers state may then have no reason any more.
     */
    @Test
    fun onlyAnIssuerThatSaysSoMayAnswerUnencrypted() {
        WeBuildProfiles.ALL.forEach { profile ->
            assertEquals(
                profile.name,
                (profile.issuers as IssuersChoice.Replace).issuers.associate { issuer ->
                    issuer.identifier to when (issuer.responseEncryption) {
                        ResponseEncryptionChoice.Inherit -> CredentialResponseEncryptionPolicy.REQUIRED
                        ResponseEncryptionChoice.IfSupported -> CredentialResponseEncryptionPolicy.SUPPORTED
                    }
                },
                configOf(profile).issuersConfig.associate { issuer ->
                    issuer.issuerUrl to issuer.config.responseEncryptionConfig.credentialResponseEncryptionPolicy
                },
            )
        }
    }

    @Test
    fun aWeBuildProfileReusesPidsAsOtherDocuments() {
        WeBuildProfiles.ALL.forEach { profile ->
            val issuance = configOf(profile).documentIssuanceConfig

            listOf(DocumentIdentifier.MdocPid, DocumentIdentifier.SdJwtPid).forEach { pid ->
                assertEquals(profile.name, issuance.defaultPolicy, issuance.getPolicyForDocument(pid))
            }
        }
    }
}
