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

package gr.grnet.eudiwallet.profile

import kotlin.test.Test
import kotlin.test.assertEquals

class ProfileSwitchRuleTest {
    private val other = Profile(id = ProfileId("other"), name = "Other")
    private val rule =
        ProfileSwitchRule(ProfileCatalog(listOf(BuiltInProfiles.UPSTREAM_DEMO, other), BuiltInProfiles.UPSTREAM_DEMO))

    @Test
    fun `another profile of this build is allowed`() {
        assertEquals(
            SwitchCheck.Allowed(other),
            rule.check(ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO), ProfileId("other")),
        )
    }

    @Test
    fun `the active profile is not a switch`() {
        assertEquals(SwitchCheck.AlreadyActive, rule.check(ActiveProfile.Known(other), ProfileId("other")))
    }

    @Test
    fun `an id no profile of this build has is refused`() {
        assertEquals(
            SwitchCheck.NotInThisBuild,
            rule.check(ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO), ProfileId("gone")),
        )
    }

    @Test
    fun `under an unknown stored profile every profile of this build is allowed`() {
        val active = ActiveProfile.Unknown(ProfileId("gone"))

        assertEquals(SwitchCheck.Allowed(other), rule.check(active, ProfileId("other")))
        assertEquals(
            SwitchCheck.Allowed(BuiltInProfiles.UPSTREAM_DEMO),
            rule.check(active, BuiltInProfiles.UPSTREAM_DEMO.id),
        )
    }
}
