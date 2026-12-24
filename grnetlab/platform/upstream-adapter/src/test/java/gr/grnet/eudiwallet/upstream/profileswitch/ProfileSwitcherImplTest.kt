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

import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.ProfileCatalog
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.profile.ProfileStore
import gr.grnet.eudiwallet.profile.ProfileSwitchRule
import gr.grnet.eudiwallet.upstream.restart.CleanRestart
import gr.grnet.eudiwallet.upstream.restart.RecordingRestarter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileSwitcherImplTest {
    private val demo = BuiltInProfiles.UPSTREAM_DEMO
    private val dev = BuiltInProfiles.UPSTREAM_DEV
    private val catalog = ProfileCatalog(BuiltInProfiles.ALL, default = demo)

    /** What happened, in order. */
    private val events = mutableListOf<String>()
    private val storage = FakeProfileStorage(events)
    private val browserList = FakeBrowserList(events)

    /** Upstream's stop: true once the work has ended. */
    private var stopWork: suspend () -> Boolean = { true }

    private fun TestScope.switcher(active: ActiveProfile = ActiveProfile.Known(demo)) = ProfileSwitcherImpl(
        active = active,
        store = ProfileStore(storage, catalog),
        rule = ProfileSwitchRule(catalog),
        browserList = { browserList },
        restart = CleanRestart(
            stopBackgroundWork = {
                stopWork().also { events += "work stopped" }
            },
            restarter = RecordingRestarter(events),
            logController = mock(),
            workWait = 5.seconds,
        ),
        logController = mock(),
        scope = backgroundScope,
        dispatcher = StandardTestDispatcher(testScheduler),
        listWait = 2.seconds,
    )

    @Test
    fun `a switch saves the profile, lets the work end, empties the browsers' list and restarts`() = runTest {
        assertEquals(SwitchOutcome.Restarting, switcher().switchTo(dev.id))
        assertEquals(listOf("open upstream-dev", "work stopped", "empty list", "restart"), events)
    }

    @Test
    fun `the open profile and one this build does not have are refused, and nothing is done`() = runTest {
        assertEquals(SwitchOutcome.Refused, switcher().switchTo(demo.id))
        assertEquals(SwitchOutcome.Refused, switcher().switchTo(ProfileId("gone")))
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun `under a profile this build does not have, a switch is the way out`() = runTest {
        val switcher = switcher(ActiveProfile.Unknown(ProfileId("gone")))

        assertEquals(SwitchOutcome.Restarting, switcher.switchTo(demo.id))
        assertEquals("open upstream-demo", events.first())
    }

    @Test
    fun `a profile that cannot be saved fails, with no restart, and that stays the answer`() = runTest {
        storage.writesFail = true
        val switcher = switcher()
        val failed = SwitchOutcome.Failed("IllegalStateException: disk full")

        assertEquals(failed, switcher.switchTo(dev.id))
        storage.writesFail = false
        assertEquals(failed, switcher.switchTo(dev.id))

        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun `work and a browsers' list that fail do not stop the switch`() = runTest {
        stopWork = { error("no WorkManager") }
        browserList.before = { error("no Play services") }

        assertEquals(SwitchOutcome.Restarting, switcher().switchTo(dev.id))

        assertEquals(listOf("open upstream-dev", "restart"), events)
    }

    @Test
    fun `work and a browsers' list that hang are waited for 5 s and 2 s`() = runTest {
        stopWork = { awaitCancellation() }
        browserList.before = { awaitCancellation() }

        assertEquals(SwitchOutcome.Restarting, switcher().switchTo(dev.id))

        assertEquals(7.seconds.inWholeMilliseconds, currentTime)
        assertEquals(listOf("open upstream-dev", "restart"), events)
    }

    @Test
    fun `a switch outlives its caller, and a second call waits for it`() = runTest {
        val gate = CompletableDeferred<Unit>()
        browserList.before = { gate.await() }
        val switcher = switcher()
        val caller = launch { switcher.switchTo(dev.id) }
        runCurrent()
        caller.cancel()
        gate.complete(Unit)

        assertEquals(SwitchOutcome.Restarting, switcher.switchTo(dev.id))
        assertEquals(listOf("open upstream-dev", "work stopped", "empty list", "restart"), events)
    }

    @Test
    fun `ending the process does not start the app again`() = runTest {
        switcher().endProcess()

        assertEquals(listOf("end"), events)
    }
}
