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

import androidx.annotation.Keep
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import eu.europa.ec.assemblylogic.di.AppContribution
import gr.grnet.eudiwallet.demos.adapter.di.demosAdapterModule
import gr.grnet.eudiwallet.demos.di.demosFeatureModule
import gr.grnet.eudiwallet.demos.router.grnetlabDemosGraph
import gr.grnet.eudiwallet.keyprotection.adapter.di.keyProtectionAdapterModule
import gr.grnet.eudiwallet.knowndata.adapter.di.knownDataAdapterModule
import gr.grnet.eudiwallet.knowndata.di.knownDataFeatureModule
import gr.grnet.eudiwallet.knowndata.router.grnetlabKnownDataGraph
import gr.grnet.eudiwallet.notices.adapter.di.noticesAdapterModule
import gr.grnet.eudiwallet.profile.wallet.di.profileWalletAdapterModule
import gr.grnet.eudiwallet.servercheck.di.serverCheckAdapterModule
import gr.grnet.eudiwallet.setup.di.setupFeatureModule
import gr.grnet.eudiwallet.setup.router.grnetlabSetupGraph
import gr.grnet.eudiwallet.upstream.di.upstreamAdapterModule
import org.koin.core.module.Module

/**
 * The fork's one wiring point (grnetlab/docs/ARCHITECTURE.md, "One wiring point"). Hook H3
 * finds it through META-INF/services in this flavour only and loads [modules] after upstream's,
 * in this order; hook H4 adds [graphs] after upstream's navigation graphs. Our Koin modules and
 * graphs are listed here and nowhere else, and this build's profiles, tools and demos beside it, in
 * BuildProfiles.kt, BuildTools.kt and BuildDemos.kt.
 */
@Keep
class GrnetlabContribution : AppContribution {
    override val modules: List<Module> = listOf(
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
    )

    override fun NavGraphBuilder.graphs(navController: NavController) {
        grnetlabSetupGraph(navController)
        grnetlabKnownDataGraph(navController)
        grnetlabDemosGraph(navController)
    }
}
