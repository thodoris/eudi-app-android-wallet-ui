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

class ProfileStoreTest {
    private class FakeStorage(var stored: String?) : ProfileStorage {
        val written = mutableListOf<String>()

        override fun read(): String? = stored

        override fun write(id: String) {
            written += id
            stored = id
        }
    }

    private val other = Profile(id = ProfileId("other"), name = "Other")
    private val profiles = listOf(BuiltInProfiles.UPSTREAM_DEMO, other)

    @Test
    fun `a first start writes the default and runs with it`() {
        val storage = FakeStorage(stored = null)

        val active = ProfileStore(storage, profiles, BuiltInProfiles.UPSTREAM_DEMO).active()

        assertEquals(ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO), active)
        assertEquals(listOf("upstream-demo"), storage.written)
    }

    @Test
    fun `a stored id selects its profile and writes nothing`() {
        val storage = FakeStorage(stored = "other")

        val active = ProfileStore(storage, profiles, BuiltInProfiles.UPSTREAM_DEMO).active()

        assertEquals(ActiveProfile.Known(other), active)
        assertEquals(emptyList(), storage.written)
    }

    @Test
    fun `an unknown stored id stays unknown and is kept`() {
        val storage = FakeStorage(stored = "gone")

        val active = ProfileStore(storage, profiles, BuiltInProfiles.UPSTREAM_DEMO).active()

        assertEquals(ActiveProfile.Unknown(ProfileId("gone")), active)
        assertEquals("gone", storage.stored)
        assertEquals(emptyList(), storage.written)
    }

    @Test
    fun `the active profile's id is the stored one, known or not`() {
        assertEquals(ProfileId("other"), ActiveProfile.Known(other).id)
        assertEquals(ProfileId("gone"), ActiveProfile.Unknown(ProfileId("gone")).id)
    }

    @Test
    fun `the built-in profiles' ids never change, since phones keep them`() {
        assertEquals(listOf("upstream-demo", "upstream-dev"), BuiltInProfiles.ALL.map { it.id.value })
    }

    @Test
    fun `the built-in profiles start with Upstream demo, which inherits everything`() {
        assertEquals(BuiltInProfiles.UPSTREAM_DEMO, BuiltInProfiles.ALL.first())
        assertEquals(BuiltInProfiles.UPSTREAM_DEMO, BuiltInProfiles.DEFAULT)
        assertEquals(IssuersChoice.Inherit, BuiltInProfiles.UPSTREAM_DEMO.issuers)
        assertEquals(WalletProviderHostChoice.Inherit, BuiltInProfiles.UPSTREAM_DEMO.walletProviderHost)
        assertEquals(SigningServiceChoice.Inherit, BuiltInProfiles.UPSTREAM_DEMO.signingService)
    }
}
