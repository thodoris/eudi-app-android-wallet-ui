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

import eu.europa.ec.assemblylogic.di.AppContribution
import gr.grnet.eudiwallet.demos.adapter.di.demosAdapterModule
import gr.grnet.eudiwallet.demos.di.demosFeatureModule
import gr.grnet.eudiwallet.keyprotection.adapter.di.keyProtectionAdapterModule
import gr.grnet.eudiwallet.knowndata.adapter.di.knownDataAdapterModule
import gr.grnet.eudiwallet.knowndata.di.knownDataFeatureModule
import gr.grnet.eudiwallet.notices.adapter.di.noticesAdapterModule
import gr.grnet.eudiwallet.profile.wallet.di.profileWalletAdapterModule
import gr.grnet.eudiwallet.servercheck.di.serverCheckAdapterModule
import gr.grnet.eudiwallet.setup.di.setupFeatureModule
import gr.grnet.eudiwallet.upstream.di.upstreamAdapterModule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.ServiceLoader

class GrnetlabContributionTest {
    @Test
    fun theFlavourNamesExactlyOneContributionTheWiringPoint() {
        val found = ServiceLoader
            .load(AppContribution::class.java, AppContribution::class.java.classLoader)
            .map { it.javaClass }

        assertEquals(listOf(GrnetlabContribution::class.java), found)
    }

    @Test
    fun theWiringPointListsOurModulesInOrder() {
        assertEquals(
            listOf(
                buildProfilesModule,
                buildToolsModule,
                buildDemosModule,
                upstreamAdapterModule,
                profileWalletAdapterModule,
                noticesAdapterModule,
                keyProtectionAdapterModule,
                knownDataAdapterModule,
                demosAdapterModule,
                serverCheckAdapterModule,
                setupFeatureModule,
                knownDataFeatureModule,
                demosFeatureModule,
            ),
            GrnetlabContribution().modules,
        )
    }
}
