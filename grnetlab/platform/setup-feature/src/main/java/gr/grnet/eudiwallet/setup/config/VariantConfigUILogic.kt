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
 * Upstream's UI configuration [base], with the blocking screen of an unknown profile among the
 * screens a locked wallet may show. The lock checks then leave a locked wallet on it, as on
 * upstream's login, instead of sending it back to the splash, which would show it again.
 */
class VariantConfigUILogic(
    val base: ConfigUILogic,
) : ConfigUILogic by base {
    override val loginScreens: List<Screen>
        get() = base.loginScreens + GrnetlabScreens.ProfileBlocked
}
