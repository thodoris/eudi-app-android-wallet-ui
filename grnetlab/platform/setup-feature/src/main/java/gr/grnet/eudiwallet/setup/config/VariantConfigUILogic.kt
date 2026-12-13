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

package gr.grnet.eudiwallet.setup.config

import eu.europa.ec.uilogic.config.ConfigUILogic
import eu.europa.ec.uilogic.navigation.Screen
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens

/**
 * Upstream's UI configuration [base], with two of our screens among those a locked wallet may
 * show: the blocking screen of an unknown profile, and the switch step, which finishes a pending
 * switch at a start while the wallet is locked. The lock checks then leave a locked wallet on
 * them, as on upstream's login, instead of sending it back to the splash, which would route it
 * there again. The switcher, not the navigation, checks the session before a switch. The switch
 * step is also a protected flow, as upstream's reset screen: a background lock waits longer
 * while it runs.
 */
class VariantConfigUILogic(
    val base: ConfigUILogic,
) : ConfigUILogic by base {
    override val loginScreens: List<Screen>
        get() = base.loginScreens + GrnetlabScreens.ProfileBlocked + GrnetlabScreens.ProfileSwitch

    override val protectedFlowScreens: List<Screen>
        get() = base.protectedFlowScreens + GrnetlabScreens.ProfileSwitch
}
