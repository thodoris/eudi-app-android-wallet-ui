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
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ProfileCatalogTest {
    private val demo = BuiltInProfiles.UPSTREAM_DEMO
    private fun profile(id: String) = Profile(id = ProfileId(id), name = id)

    @Test
    fun `a profile is found by its stored id, and an id of another build is not`() {
        val catalog = ProfileCatalog(listOf(demo, profile("pilot-2")), default = demo)

        assertEquals(profile("pilot-2"), catalog.find("pilot-2"))
        assertNull(catalog.find("gone"))
    }

    @Test
    fun `an id used twice is refused`() {
        val error = assertFailsWith<IllegalArgumentException> {
            ProfileCatalog(listOf(demo, profile("upstream-demo")), default = demo)
        }

        assertEquals("Profile ids used twice: [upstream-demo]", error.message)
    }

    @Test
    fun `an id that cannot travel in a route as it is is refused`() {
        listOf("Pilot", "pilot 2", "pilot/2", "pilot?x=1", "-pilot", "pilot--2", "").forEach { id ->
            assertFailsWith<IllegalArgumentException>(id) { ProfileCatalog(listOf(demo, profile(id)), default = demo) }
        }
    }

    @Test
    fun `the default must be among the profiles, and there is at least one`() {
        assertFailsWith<IllegalArgumentException> { ProfileCatalog(listOf(profile("pilot")), default = demo) }
        assertFailsWith<IllegalArgumentException> { ProfileCatalog(emptyList(), default = demo) }
    }

    @Test
    fun `the built-in profiles meet the catalogue's rules, which are checked when it is made`() {
        val catalog = ProfileCatalog(BuiltInProfiles.ALL, default = demo)

        assertEquals(listOf(BuiltInProfiles.UPSTREAM_DEMO, BuiltInProfiles.UPSTREAM_DEV), catalog.profiles)
    }
}
