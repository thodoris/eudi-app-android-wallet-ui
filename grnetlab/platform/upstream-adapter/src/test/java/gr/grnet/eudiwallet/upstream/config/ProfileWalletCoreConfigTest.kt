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

import eu.europa.ec.corelogic.config.WalletCoreConfig
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.ProfileId
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.Mockito.mockingDetails
import org.mockito.kotlin.mock

class ProfileWalletCoreConfigTest {
    private val settings = WalletCoreConfig::class.java.methods.filter { it.parameterCount == 0 }

    /** The names of upstream's settings that [active]'s configuration read from upstream. */
    private fun readFromUpstream(active: ActiveProfile): Set<String> {
        val upstream = mock<WalletCoreConfig>()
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
