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

import gr.grnet.eudiwallet.profile.BuiltInProfiles
import org.junit.Assert.assertEquals
import org.junit.Test

class BuildProfilesTest {
    @Test
    fun thisBuildHasThePlatformsProfilesThenThePilotsAndStartsWithUpstreamDemo() {
        assertEquals(
            listOf("upstream-demo", "upstream-dev", "webuild"),
            buildProfiles.profiles.map { it.id.value },
        )
        assertEquals(BuiltInProfiles.UPSTREAM_DEMO, buildProfiles.default)
    }
}
