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

import gr.grnet.eudiwallet.demos.DemoCatalog
import gr.grnet.eudiwallet.demos.EuTestDemos
import gr.grnet.eudiwallet.demos.WalletScreen
import gr.grnet.eudiwallet.demos.navigation.DemoLink
import gr.grnet.eudiwallet.demos.navigation.DemoLinks
import gr.grnet.eudiwallet.knowndata.navigation.KnownDataScreens
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import org.koin.core.module.Module
import org.koin.dsl.module
import gr.grnet.eudiwallet.knowndata.R as KnownDataR

/**
 * The demos of this build, in the order the menu shows them. A demo joins here, with one entry; a
 * pilot's stands in that pilot's module, because platform code may not name pilots (grnetlab/docs/adr/0016-*).
 */
internal val buildDemos = DemoCatalog(EuTestDemos.ALL)

/** Where the demos lead, under each screen's own title: their module may not name other screen modules. */
internal val demoLinks = DemoLinks(
    profilesRoute = GrnetlabScreens.Profiles.screenRoute,
    linkTo = { screen ->
        when (screen) {
            WalletScreen.LATEST_EXPLANATION -> DemoLink(
                title = KnownDataR.string.grnetlab_explain_title,
                route = KnownDataScreens.LatestExplanation.screenRoute,
            )
            WalletScreen.WHAT_THEY_KNOW -> DemoLink(
                title = KnownDataR.string.grnetlab_known_data_title,
                route = KnownDataScreens.Parties.screenRoute,
            )
        }
    },
)

/** Binds [buildDemos] and [demoLinks], which the demos' screens read. */
internal val buildDemosModule: Module = module {
    single { buildDemos }
    single { demoLinks }
}
