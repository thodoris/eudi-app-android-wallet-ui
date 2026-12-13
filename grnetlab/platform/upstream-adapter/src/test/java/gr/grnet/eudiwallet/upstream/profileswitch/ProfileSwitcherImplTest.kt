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

import eu.europa.ec.authenticationlogic.controller.session.SessionController
import eu.europa.ec.authenticationlogic.controller.storage.PinStorageController
import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.corelogic.controller.ResetWalletPartialState
import eu.europa.ec.corelogic.controller.WalletCoreResetController
import gr.grnet.eudiwallet.profile.ActiveProfile
import gr.grnet.eudiwallet.profile.BuiltInProfiles
import gr.grnet.eudiwallet.profile.ProfileId
import gr.grnet.eudiwallet.profile.ProfileStorage
import gr.grnet.eudiwallet.profile.ProfileStore
import gr.grnet.eudiwallet.profile.ProfileSwitchRule
import gr.grnet.eudiwallet.upstream.profileswitch.SwitchOutcome.Failed.Stage
import gr.grnet.eudiwallet.upstream.profileswitch.SwitchOutcome.Refused.Reason
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.onBlocking

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileSwitcherImplTest {
    private val dev = BuiltInProfiles.UPSTREAM_DEV.id

    /** What happened, in order: the storage's writes, the reset and the restart. */
    private val events = mutableListOf<String>()

    private inner class FakeStorage(var pending: String? = null) : ProfileStorage {
        var stored: String? = "upstream-demo"
        var failingWrite: String? = null

        override fun read(): String? = stored

        override fun write(id: String) = record("write $id") { stored = id }

        override fun readPendingSwitch(): String? = pending

        override fun writePendingSwitch(id: String) = record("mark $id") { pending = id }

        override fun completeSwitch(id: String) = record("complete $id") {
            stored = id
            pending = null
        }

        override fun clearPendingSwitch() = record("clear mark") { pending = null }

        private fun record(event: String, change: () -> Unit) {
            val failing = failingWrite
            check(failing == null || !event.startsWith(failing)) { "disk full" }
            change()
            events += event
        }
    }

    private inner class FakeReset : WalletCoreResetController {
        var result = CompletableDeferred<ResetWalletPartialState>(ResetWalletPartialState.Success)
        var throwing: Throwable? = null

        override suspend fun resetWallet(): ResetWalletPartialState {
            events += "reset"
            throwing?.let { throw it }
            return result.await()
        }
    }

    private inner class FakeRestarter : AppRestarter {
        var failing = false

        override fun restart() {
            check(!failing) { "no launcher" }
            events += "restart"
        }

        override fun end() {
            events += "end"
        }
    }

    private val storage = FakeStorage()
    private val reset = FakeReset()
    private val restarter = FakeRestarter()

    /** Makes upstream's reset controller, as Koin would when a switch runs. */
    private var makeReset: () -> WalletCoreResetController = { reset }
    private var unlocked = true
    private var hasPin = true

    /** Records the session's unlocked check among the events. */
    private var traceSession = false
    private val session = mock<SessionController> {
        on { runIfUnlocked(any()) } doAnswer { call ->
            if (traceSession) events += "session check begins"
            if (unlocked) call.getArgument<() -> Unit>(0).invoke()
            if (traceSession) events += "session check ends"
            unlocked
        }
    }
    private val pins = mock<PinStorageController> { onBlocking { hasPin() } doAnswer { hasPin } }

    private fun TestScope.switcher(
        active: ActiveProfile = ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO),
        dispatcher: TestDispatcher = StandardTestDispatcher(testScheduler),
    ) = ProfileSwitcherImpl(
        active = active,
        store = ProfileStore(storage, BuiltInProfiles.CATALOG),
        rule = ProfileSwitchRule(BuiltInProfiles.CATALOG),
        sessionController = session,
        pinStorageController = pins,
        steps = SwitchSteps(
            store = ProfileStore(storage, BuiltInProfiles.CATALOG),
            resetController = { makeReset() },
            restarter = restarter,
            logController = mock<LogController>(),
        ),
        scope = backgroundScope,
        dispatcher = dispatcher,
    )

    @Test
    fun `a switch marks, resets, saves the profile with the mark removed, then restarts`() = runTest {
        assertEquals(SwitchOutcome.Restarting, switcher().switchTo(dev))

        assertEquals(listOf("mark upstream-dev", "reset", "complete upstream-dev", "restart"), events)
        assertEquals("upstream-dev" to null, storage.stored to storage.pending)
    }

    @Test
    fun `the active profile or one this build does not have is refused, and nothing happens`() = runTest {
        assertEquals(SwitchOutcome.Refused(Reason.NOT_ALLOWED), switcher().switchTo(BuiltInProfiles.UPSTREAM_DEMO.id))
        assertEquals(SwitchOutcome.Refused(Reason.NOT_ALLOWED), switcher().switchTo(ProfileId("gone")))
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun `with a PIN the switch starts inside the session's unlocked check`() = runTest {
        traceSession = true
        reset.result = CompletableDeferred()
        val switcher = switcher(dispatcher = UnconfinedTestDispatcher(testScheduler))

        val outcome = async { switcher.switchTo(dev) }
        runCurrent()

        assertEquals(listOf("session check begins", "mark upstream-dev", "reset", "session check ends"), events)
        reset.result.complete(ResetWalletPartialState.Success)
        assertEquals(SwitchOutcome.Restarting, outcome.await())
    }

    @Test
    fun `a locked session with a PIN is refused, and nothing happens`() = runTest {
        unlocked = false

        assertEquals(SwitchOutcome.Refused(Reason.LOCKED), switcher().switchTo(dev))
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun `without a PIN there is nothing to protect: a locked session switches`() = runTest {
        unlocked = false
        hasPin = false

        assertEquals(SwitchOutcome.Restarting, switcher().switchTo(dev))
        assertEquals("restart", events.last())
    }

    @Test
    fun `under an unknown stored profile a switch to a profile of this build runs`() = runTest {
        storage.stored = "gone"

        assertEquals(SwitchOutcome.Restarting, switcher(ActiveProfile.Unknown(ProfileId("gone"))).switchTo(dev))
        assertEquals("upstream-dev", storage.stored)
    }

    @Test
    fun `a failed reset clears the mark, saves nothing and shows upstream's text`() = runTest {
        reset.result = CompletableDeferred(ResetWalletPartialState.Failure("documents left"))

        val outcome = switcher().switchTo(dev)

        assertEquals(SwitchOutcome.Failed(Stage.RESET, "documents left"), outcome)
        assertEquals(listOf("mark upstream-dev", "reset", "clear mark"), events)
        assertEquals("upstream-demo" to null, storage.stored to storage.pending)
    }

    @Test
    fun `a reset that throws ends as a failed reset, with the mark cleared`() = runTest {
        reset.throwing = IllegalStateException("database closed")

        val outcome = switcher().switchTo(dev)

        assertEquals(SwitchOutcome.Failed(Stage.RESET, "IllegalStateException: database closed"), outcome)
        assertEquals(listOf("mark upstream-dev", "reset", "clear mark"), events)
        assertEquals("upstream-demo" to null, storage.stored to storage.pending)
    }

    @Test
    fun `a reset controller that cannot be made ends as a failed reset, before anything is deleted`() = runTest {
        makeReset = { throw IllegalArgumentException("No move for: https://new.example") }

        val outcome = switcher().switchTo(dev)

        assertEquals(Stage.RESET, (outcome as SwitchOutcome.Failed).stage)
        assertEquals(listOf("mark upstream-dev", "clear mark"), events)
        assertEquals(null, storage.pending)
    }

    @Test
    fun `a failed reset whose mark cannot be cleared keeps the switch due`() = runTest {
        reset.result = CompletableDeferred(ResetWalletPartialState.Failure("documents left"))
        storage.failingWrite = "clear"

        val outcome = switcher().switchTo(dev)

        assertEquals(SwitchOutcome.Failed(Stage.RESET_MARK_KEPT, "documents left"), outcome)
        assertEquals("upstream-demo" to "upstream-dev", storage.stored to storage.pending)
    }

    @Test
    fun `a mark that cannot be saved stops the switch before the reset, and is removed again`() = runTest {
        storage.failingWrite = "mark"

        val outcome = switcher().switchTo(dev)

        assertEquals(Stage.BEFORE_RESET, (outcome as SwitchOutcome.Failed).stage)
        assertEquals(listOf("clear mark"), events)
    }

    @Test
    fun `an app that cannot restart keeps the new profile saved`() = runTest {
        restarter.failing = true

        val outcome = switcher().switchTo(dev)

        assertEquals(SwitchOutcome.Failed(Stage.RESTART, "IllegalStateException: no launcher"), outcome)
        assertEquals("upstream-dev" to null, storage.stored to storage.pending)
    }

    @Test
    fun `ending the process goes to the restarter, without a restart`() = runTest {
        switcher().endProcess()

        assertEquals(listOf("end"), events)
    }

    @Test
    fun `every stage says whether Retry can help and whether Close must end the process`() {
        val rules = mapOf(
            Stage.BEFORE_RESET to (true to false),
            Stage.RESET to (true to false),
            Stage.RESET_MARK_KEPT to (true to true),
            Stage.AFTER_RESET to (false to true),
            Stage.RESTART to (false to true),
        )

        assertEquals(rules, Stage.entries.associateWith { it.canRetry to it.closeEndsProcess })
    }

    @Test
    fun `a profile that cannot be saved after the reset keeps the mark for the next start, and no restart`() =
        runTest {
            storage.failingWrite = "complete"

            val outcome = switcher().switchTo(dev)

            assertEquals(Stage.AFTER_RESET, (outcome as SwitchOutcome.Failed).stage)
            assertEquals(listOf("mark upstream-dev", "reset"), events)
            assertEquals("upstream-dev", storage.pending)
        }

    @Test
    fun `a second call for the same profile waits for the switch already running`() = runTest {
        reset.result = CompletableDeferred()
        val switcher = switcher()

        val first = async { switcher.switchTo(dev) }
        runCurrent()
        val second = async { switcher.finishPendingSwitch() }
        runCurrent()

        reset.result.complete(ResetWalletPartialState.Success)
        assertEquals(SwitchOutcome.Restarting to SwitchOutcome.Restarting, first.await() to second.await())
        assertEquals(1, events.count { it == "reset" })
    }

    @Test
    fun `a switch to another profile while one runs is refused`() = runTest {
        reset.result = CompletableDeferred()
        storage.stored = "gone"
        val switcher = switcher(ActiveProfile.Unknown(ProfileId("gone")))

        val first = async { switcher.switchTo(dev) }
        runCurrent()
        assertEquals(
            SwitchOutcome.Refused(Reason.ALREADY_RUNNING),
            switcher.switchTo(BuiltInProfiles.UPSTREAM_DEMO.id),
        )

        reset.result.complete(ResetWalletPartialState.Success)
        assertEquals(SwitchOutcome.Restarting, first.await())
        assertEquals(1, events.count { it == "reset" })
    }

    @Test
    fun `the caller's cancel ends only its wait: the switch still saves and restarts`() = runTest {
        reset.result = CompletableDeferred()
        val caller = launch { switcher().switchTo(dev) }
        runCurrent()

        caller.cancel()
        reset.result.complete(ResetWalletPartialState.Success)
        advanceUntilIdle()

        assertEquals(listOf("mark upstream-dev", "reset", "complete upstream-dev", "restart"), events)
    }

    @Test
    fun `a pending switch is finished without the session check, a locked session with a PIN included`() = runTest {
        storage.pending = "upstream-dev"
        unlocked = false
        val switcher = switcher()

        assertEquals(dev, switcher.pendingSwitch())
        assertEquals(SwitchOutcome.Restarting, switcher.finishPendingSwitch())
        assertEquals(listOf("mark upstream-dev", "reset", "complete upstream-dev", "restart"), events)
    }

    @Test
    fun `a pending switch whose reset fails again stays due for the next start`() = runTest {
        storage.pending = "upstream-dev"
        reset.result = CompletableDeferred(ResetWalletPartialState.Failure("a worker is still running"))

        val outcome = switcher().finishPendingSwitch()

        assertEquals(SwitchOutcome.Failed(Stage.RESET_MARK_KEPT, "a worker is still running"), outcome)
        assertEquals(listOf("mark upstream-dev", "reset"), events)
        assertEquals("upstream-demo" to "upstream-dev", storage.stored to storage.pending)
    }

    @Test
    fun `with no pending switch there is nothing to finish`() = runTest {
        assertEquals(null, switcher().pendingSwitch())
        assertEquals(SwitchOutcome.Refused(Reason.NOTHING_PENDING), switcher().finishPendingSwitch())
        assertEquals(emptyList<String>(), events)
    }
}
