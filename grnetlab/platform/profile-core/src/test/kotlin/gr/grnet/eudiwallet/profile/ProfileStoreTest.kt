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
import kotlin.test.assertNull

class ProfileStoreTest {
    private class FakeStorage(var stored: String?, var pending: String? = null) : ProfileStorage {
        val written = mutableListOf<String>()
        var writeFails = false

        override fun read(): String? = stored

        override fun write(id: String) {
            written += id
            check(!writeFails) { "disk full" }
            stored = id
        }

        override fun readPendingSwitch(): String? = pending

        override fun writePendingSwitch(id: String) {
            pending = id
        }

        override fun completeSwitch(id: String) {
            stored = id
            pending = null
        }

        var clearFails = false

        override fun clearPendingSwitch() {
            pending = null
            check(!clearFails) { "disk full" }
        }
    }

    private val other = Profile(id = ProfileId("other"), name = "Other")
    private val profiles = ProfileCatalog(listOf(BuiltInProfiles.UPSTREAM_DEMO, other), BuiltInProfiles.UPSTREAM_DEMO)

    @Test
    fun `a first start writes the default and runs with it`() {
        val storage = FakeStorage(stored = null)

        val active = ProfileStore(storage, profiles).active()

        assertEquals(ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO), active)
        assertEquals(listOf("upstream-demo"), storage.written)
    }

    @Test
    fun `a first start whose write fails still runs with the default, and the next start writes it again`() {
        val storage = FakeStorage(stored = null).apply { writeFails = true }
        val failures = mutableListOf<Throwable>()

        val store = ProfileStore(storage, profiles, bestEffortFailed = { failures += it })
        assertEquals(ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO), store.active())
        assertEquals(listOf("disk full"), failures.map { it.message })
        storage.writeFails = false
        assertEquals(ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO), ProfileStore(storage, profiles).active())
        assertEquals(listOf("upstream-demo", "upstream-demo"), storage.written)
        assertEquals("upstream-demo", storage.stored)
    }

    @Test
    fun `a report of a failed best-effort write that fails itself does not stop the start`() {
        val storage = FakeStorage(stored = null, pending = "gone").apply {
            writeFails = true
            clearFails = true
        }
        val store = ProfileStore(storage, profiles, bestEffortFailed = { error("log full") })

        assertEquals(ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO), store.active())
        assertNull(store.pendingSwitch())
    }

    @Test
    fun `a stored id selects its profile and writes nothing`() {
        val storage = FakeStorage(stored = "other")

        val active = ProfileStore(storage, profiles).active()

        assertEquals(ActiveProfile.Known(other), active)
        assertEquals(emptyList(), storage.written)
    }

    @Test
    fun `an unknown stored id stays unknown and is kept`() {
        val storage = FakeStorage(stored = "gone")

        val active = ProfileStore(storage, profiles).active()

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
    fun `no mark, no pending switch`() {
        assertNull(ProfileStore(FakeStorage(stored = "upstream-demo"), profiles).pendingSwitch())
    }

    @Test
    fun `a marked switch to a profile of this build is pending, and stays marked`() {
        val storage = FakeStorage(stored = "upstream-demo", pending = "other")

        assertEquals(other, ProfileStore(storage, profiles).pendingSwitch())
        assertEquals("other", storage.pending)
        assertEquals("upstream-demo", storage.stored)
    }

    @Test
    fun `a marked switch to a profile this build does not have is forgotten, the stored profile kept`() {
        val storage = FakeStorage(stored = "upstream-demo", pending = "gone")

        assertNull(ProfileStore(storage, profiles).pendingSwitch())
        assertNull(storage.pending)
        assertEquals("upstream-demo", storage.stored)
    }

    @Test
    fun `forgetting that target is best effort, a failed write does not stop the start`() {
        val storage = FakeStorage(stored = "upstream-demo", pending = "gone").apply { clearFails = true }
        val failures = mutableListOf<Throwable>()

        assertNull(ProfileStore(storage, profiles, bestEffortFailed = { failures += it }).pendingSwitch())
        assertEquals(listOf("disk full"), failures.map { it.message })
    }

    @Test
    fun `a switch is marked, then completed in one write, or its mark cleared`() {
        val storage = FakeStorage(stored = "upstream-demo")
        val store = ProfileStore(storage, profiles)

        store.markSwitch(other)
        assertEquals("other", storage.pending)
        store.completeSwitch(other)
        assertEquals("other" to null, storage.stored to storage.pending)

        store.markSwitch(BuiltInProfiles.UPSTREAM_DEMO)
        store.clearSwitchMark()
        assertEquals("other" to null, storage.stored to storage.pending)
    }

    @Test
    fun `the built-in profiles' ids never change, since phones keep them`() {
        assertEquals(listOf("upstream-demo", "upstream-dev"), BuiltInProfiles.CATALOG.profiles.map { it.id.value })
    }

    @Test
    fun `the built-in profiles start with Upstream demo, which inherits everything`() {
        assertEquals(BuiltInProfiles.UPSTREAM_DEMO, BuiltInProfiles.CATALOG.profiles.first())
        assertEquals(BuiltInProfiles.UPSTREAM_DEMO, BuiltInProfiles.CATALOG.default)
        assertEquals(IssuersChoice.Inherit, BuiltInProfiles.UPSTREAM_DEMO.issuers)
        assertEquals(WalletProviderHostChoice.Inherit, BuiltInProfiles.UPSTREAM_DEMO.walletProviderHost)
        assertEquals(SigningServiceChoice.Inherit, BuiltInProfiles.UPSTREAM_DEMO.signingService)
        assertEquals(TrustChoice.Inherit, BuiltInProfiles.UPSTREAM_DEMO.trust)
        assertEquals(PidUseChoice.Inherit, BuiltInProfiles.UPSTREAM_DEMO.pidUse)
    }
}
