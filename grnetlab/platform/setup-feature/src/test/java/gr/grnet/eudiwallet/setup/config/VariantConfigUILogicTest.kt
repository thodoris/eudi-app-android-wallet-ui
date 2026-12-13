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

import eu.europa.ec.uilogic.config.ConfigUILogicImpl
import gr.grnet.eudiwallet.setup.navigation.GrnetlabScreens
import org.junit.Assert.assertEquals
import org.junit.Test

class VariantConfigUILogicTest {
    private val upstream = ConfigUILogicImpl()
    private val variant = VariantConfigUILogic(upstream)

    @Test
    fun `a locked wallet may also show the blocking screen and the switch step, after upstream's login screens`() {
        assertEquals(
            upstream.loginScreens + GrnetlabScreens.ProfileBlocked + GrnetlabScreens.ProfileSwitch,
            variant.loginScreens,
        )
    }

    @Test
    fun `the switch step is a protected flow, after upstream's, as upstream's reset screen is`() {
        assertEquals(upstream.protectedFlowScreens + GrnetlabScreens.ProfileSwitch, variant.protectedFlowScreens)
    }

    @Test
    fun `everything else is upstream's`() {
        assertEquals(upstream.dashboardScreenIdentifier, variant.dashboardScreenIdentifier)
        assertEquals(upstream.issuanceScreenIdentifier, variant.issuanceScreenIdentifier)
        assertEquals(upstream.userImageClaimKeys, variant.userImageClaimKeys)
        assertEquals(upstream.shouldPreventScreenCapture, variant.shouldPreventScreenCapture)
    }
}
