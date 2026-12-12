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
import eu.europa.ec.corelogic.di.provideWalletCoreConfig
import eu.europa.ec.corelogic.provider.RegistrationCheckProvider
import eu.europa.ec.eudi.wallet.document.KeyProtectionPolicy
import eu.europa.ec.eudi.wallet.issue.openid4vci.dpop.DPopConfig
import eu.europa.ec.resourceslogic.provider.ResourceProviderImpl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * What key protection takes from upstream's configuration in this build (upstream's demo
 * flavour, made as upstream's module makes it): document keys asked for in StrongBox with
 * IfSupported, and wallet-core's default DPoP for every issuer. KeyProtectionWalletCoreConfig
 * moves only those to the TEE, and the setup card's key line (KeyProtectionRule.storage) assumes
 * them; a port that changes them fails here instead of leaving key protection without effect and
 * the card wrong (ADR-0006).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class UpstreamKeySettingsTest {
    private val upstream = provideWalletCoreConfig(
        registrationCheckProvider = RegistrationCheckOff(),
        resourceProvider = ResourceProviderImpl(RuntimeEnvironment.getApplication()),
    )

    @Test
    fun upstreamAsksForStrongBoxWhereThePhoneHasIt() {
        assertEquals(KeyProtectionPolicy.IfSupported, upstream.config.strongBoxPolicy)
    }

    @Test
    fun everyIssuerUsesWalletCoresDefaultDpop() {
        assertTrue(upstream.issuersConfig.isNotEmpty())
        upstream.issuersConfig.forEach { issuer ->
            assertEquals(issuer.issuerUrl, DPopConfig.Default, issuer.config.dpopConfig)
        }
    }

    /**
     * Upstream's configuration reads this while it builds (a suspend call a plain mock answers
     * with null); on or off, the key settings are the same.
     */
    private class RegistrationCheckOff : RegistrationCheckProvider {
        override suspend fun isEnabled(): Boolean = false

        override suspend fun setEnabled(enabled: Boolean) = Unit
    }
}
