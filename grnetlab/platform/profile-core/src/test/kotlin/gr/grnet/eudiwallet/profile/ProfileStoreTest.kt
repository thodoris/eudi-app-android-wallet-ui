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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProfileStoreTest {
    private class FakeStorage(
        var home: String?,
        var open: String? = null,
        var unfinished: String? = null,
    ) : ProfileStorage {
        val written = mutableListOf<String>()
        var writesFail = false

        private fun write(event: String, change: () -> Unit) {
            written += event
            check(!writesFail) { "disk full" }
            change()
        }

        override fun readHome(): String? = home

        override fun writeHome(id: String) = write("home $id") { home = id }

        override fun readOpen(): String? = open

        override fun open(id: String) = write("open $id") {
            open = id
            unfinished = null
        }

        override fun readUnfinishedSwitch(): String? = unfinished

        override fun clearUnfinishedSwitch() = write("forget") { unfinished = null }
    }

    private val demo = BuiltInProfiles.UPSTREAM_DEMO
    private val other = Profile(id = ProfileId("other"), name = "Other")
    private val catalog = ProfileCatalog(listOf(demo, other), demo)

    private fun store(storage: ProfileStorage) = ProfileStore(storage, catalog)

    /** The open profile and its place, as one start reads them. */
    private fun start(storage: ProfileStorage): Pair<ActiveProfile, WalletPlace> =
        store(storage).let { store -> store.active().let { it to store.placeOf(it) } }

    @Test
    fun `a first start makes the default the home profile, in upstream's files`() {
        val storage = FakeStorage(home = null)

        assertEquals(ActiveProfile.Known(demo) to WalletPlace.Upstream, start(storage))
        assertEquals(listOf("home upstream-demo"), storage.written)
    }

    @Test
    fun `a first start whose write fails still runs with the default, and the next start writes it again`() {
        val storage = FakeStorage(home = null).apply { writesFail = true }
        val failures = mutableListOf<Throwable>()

        val store = ProfileStore(storage, catalog, bestEffortFailed = { failures += it })
        assertEquals(ActiveProfile.Known(demo), store.active())
        assertEquals(WalletPlace.Upstream, store.placeOf(ActiveProfile.Known(demo)))
        assertEquals(listOf("disk full"), failures.map { it.message })

        storage.writesFail = false
        assertEquals(ActiveProfile.Known(demo) to WalletPlace.Upstream, start(storage))
        assertEquals("upstream-demo", storage.home)
    }

    @Test
    fun `a report of a failed best-effort write that fails itself does not stop the start`() {
        val storage = FakeStorage(home = null, unfinished = "gone").apply { writesFail = true }

        val store = ProfileStore(storage, catalog, bestEffortFailed = { error("log full") })

        assertEquals(ActiveProfile.Known(demo), store.active())
    }

    /** The phone of an earlier build holds only this id: its wallet is in upstream's files. */
    @Test
    fun `a wallet of an earlier build opens where it is, whatever its profile, and nothing is written`() {
        listOf("upstream-demo" to ActiveProfile.Known(demo), "other" to ActiveProfile.Known(other)).forEach {
            val storage = FakeStorage(home = it.first)

            assertEquals(it.second to WalletPlace.Upstream, start(storage))
            assertEquals(emptyList(), storage.written)
        }
    }

    @Test
    fun `a switch opens the other profile in files of its own, and going back opens the home wallet again`() {
        val storage = FakeStorage(home = "upstream-demo")

        store(storage).open(other)
        assertEquals(ActiveProfile.Known(other) to WalletPlace.Own(ProfileId("other")), start(storage))

        store(storage).open(demo)
        assertEquals(ActiveProfile.Known(demo) to WalletPlace.Upstream, start(storage))
        assertEquals(listOf("open other", "open upstream-demo"), storage.written)
    }

    /** Else the other profile would open the home profile's documents. */
    @Test
    fun `a profile opened while home was never saved still has files of its own`() {
        val storage = FakeStorage(home = null, open = "other").apply { writesFail = true }

        assertEquals(ActiveProfile.Known(other) to WalletPlace.Own(ProfileId("other")), start(storage))
    }

    @Test
    fun `an unknown profile stays unknown, home or not, and keeps its place`() {
        val gone = ActiveProfile.Unknown(ProfileId("gone"))

        val home = FakeStorage(home = "gone")
        assertEquals(gone to WalletPlace.Upstream, start(home))
        val open = FakeStorage(home = "upstream-demo", open = "gone")
        assertEquals(gone to WalletPlace.Own(ProfileId("gone")), start(open))
        assertEquals(emptyList(), home.written + open.written)
    }

    @Test
    fun `once switched, a phone stays one that has switched, back home too`() {
        val store = store(FakeStorage(home = "upstream-demo"))
        assertFalse(store.hasSwitched())

        store.open(other)
        assertTrue(store.hasSwitched())

        store.open(demo)
        assertTrue(store.hasSwitched())
    }

    @Test
    fun `a switch an earlier build left unfinished opens its target, and only once`() {
        val storage = FakeStorage(home = "upstream-demo", unfinished = "other")

        repeat(2) {
            assertEquals(ActiveProfile.Known(other) to WalletPlace.Own(ProfileId("other")), start(storage))
        }

        assertEquals(listOf("open other"), storage.written)
        assertEquals("upstream-demo", storage.home)
        assertNull(storage.unfinished)
    }

    @Test
    fun `an unfinished switch opens its target even when that cannot be saved`() {
        val storage = FakeStorage(home = "upstream-demo", unfinished = "other").apply { writesFail = true }

        assertEquals(ActiveProfile.Known(other) to WalletPlace.Own(ProfileId("other")), start(storage))
        assertEquals("other", storage.unfinished)
    }

    @Test
    fun `an unfinished switch to a profile this build does not have is forgotten`() {
        val storage = FakeStorage(home = "upstream-demo", unfinished = "gone")

        assertEquals(ActiveProfile.Known(demo) to WalletPlace.Upstream, start(storage))
        assertEquals(listOf("forget"), storage.written)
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
        assertEquals(IssuersChoice.Inherit, BuiltInProfiles.UPSTREAM_DEMO.issuers)
        assertEquals(WalletProviderHostChoice.Inherit, BuiltInProfiles.UPSTREAM_DEMO.walletProviderHost)
        assertEquals(SigningServiceChoice.Inherit, BuiltInProfiles.UPSTREAM_DEMO.signingService)
        assertEquals(TrustChoice.Inherit, BuiltInProfiles.UPSTREAM_DEMO.trust)
        assertEquals(PidUseChoice.Inherit, BuiltInProfiles.UPSTREAM_DEMO.pidUse)
    }
}
