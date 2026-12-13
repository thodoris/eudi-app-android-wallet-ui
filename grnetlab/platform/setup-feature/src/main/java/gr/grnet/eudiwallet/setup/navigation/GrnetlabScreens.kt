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
    data object Setup : Screen(name = "GRNETLAB_SETUP")

    /** Where the start gate stops a wallet set up with a profile this build does not have. */
    data object ProfileBlocked : Screen(name = "GRNETLAB_PROFILE_BLOCKED")

    /**
     * The switch step: switches to the profile [PROFILE_ID] names, reached after the user has
     * confirmed it and passed the PIN check; without it, finishes the switch a process left
     * unfinished (the start gate's route). No way back while it runs.
     */
    data object ProfileSwitch : Screen(name = "GRNETLAB_PROFILE_SWITCH", parameters = "?$PROFILE_ID={$PROFILE_ID}")

    companion object {
        const val PROFILE_ID = "profileId"
    }
}

/** The route of our screens' navigation graph, added after upstream's by hook H4. */
const val GRNETLAB_SETUP_GRAPH = "GRNETLAB_SETUP_GRAPH"
