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

package gr.grnet.eudiwallet.upstream.profileswitch

import eu.europa.ec.businesslogic.controller.log.LogController
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.ProfileCatalog
import gr.grnet.eudiwallet.profile.ProfileStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@OptIn(ExperimentalCoroutinesApi::class)
class BrowserListRefillImplTest {
    private val events = mutableListOf<String>()
    private val storage = FakeProfileStorage(events)
    private val browserList = FakeBrowserList(events)
    private val logController = mock<LogController>()

    private fun TestScope.refill(openWallet: () -> Unit = { events += "open wallet" }) {
        BrowserListRefillImpl(
            store = ProfileStore(storage, ProfileCatalog(BuiltInProfiles.ALL, BuiltInProfiles.UPSTREAM_DEMO)),
            openWallet = openWallet,
            browserList = { browserList },
            logController = logController,
            scope = backgroundScope,
            dispatcher = StandardTestDispatcher(testScheduler),
        ).start()
        runCurrent()
    }

    /** Upstream's registration hides its failures, so one fill is never known to have worked. */
    @Test
    fun `on a phone that has switched, every start fills the list from the opened wallet`() = runTest {
        storage.opened = "upstream-dev"

        repeat(2) { refill() }

        assertEquals(listOf("open wallet", "fill list", "open wallet", "fill list"), events)
    }

    @Test
    fun `on a phone that never switched the wallet is not even opened`() = runTest {
        refill()

        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun `a wallet that cannot be opened is logged and stops nothing`() = runTest {
        storage.opened = "upstream-dev"

        refill(openWallet = { error("no session") })

        val line = argumentCaptor<() -> String>()
        verify(logController).w(line.capture())
        assertTrue(line.firstValue().contains("no session"))
        assertEquals(emptyList<String>(), events)
    }
}
