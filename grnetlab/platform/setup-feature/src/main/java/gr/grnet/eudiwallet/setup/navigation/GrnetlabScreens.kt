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

package gr.grnet.eudiwallet.setup.navigation

import eu.europa.ec.uilogic.navigation.Screen

/**
 * Our platform screens, in upstream's route type. Every name starts with `GRNETLAB_`, so it can
 * never meet one of upstream's (grnetlab/docs/ARCHITECTURE.md, "One wiring point").
 */
sealed class GrnetlabScreens {
    /** The menu "Wallet setup", which leads to the next three and to this build's tools. */
    data object Setup : Screen(name = "GRNETLAB_SETUP")

    data object Profiles : Screen(name = "GRNETLAB_PROFILES")

    data object Language : Screen(name = "GRNETLAB_LANGUAGE")

    data object Diagnostics : Screen(name = "GRNETLAB_DIAGNOSTICS")

    /** Where the start gate stops a wallet set up with a profile this build does not have. */
    data object ProfileBlocked : Screen(name = "GRNETLAB_PROFILE_BLOCKED")
}

/** The route of our screens' navigation graph, added after upstream's by hook H4. */
const val GRNETLAB_SETUP_GRAPH = "GRNETLAB_SETUP_GRAPH"
