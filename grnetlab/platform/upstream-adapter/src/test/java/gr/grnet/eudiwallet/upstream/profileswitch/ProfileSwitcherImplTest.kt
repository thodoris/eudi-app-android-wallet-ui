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
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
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

        override suspend fun resetWallet(): ResetWalletPartialState {
            events += "reset"
            return result.await()
        }
    }

    private val storage = FakeStorage()
    private val reset = FakeReset()
    private var unlocked = true
    private var hasPin = true
    private val session = mock<SessionController> {
        on { runIfUnlocked(any()) } doAnswer { call ->
            if (unlocked) call.getArgument<() -> Unit>(0).invoke()
            unlocked
        }
    }
    private val pins = mock<PinStorageController> { onBlocking { hasPin() } doAnswer { hasPin } }

    private fun TestScope.switcher(active: ActiveProfile = ActiveProfile.Known(BuiltInProfiles.UPSTREAM_DEMO)) =
        ProfileSwitcherImpl(
            active = active,
            store = ProfileStore(storage),
            rule = ProfileSwitchRule(),
            sessionController = session,
            pinStorageController = pins,
            steps = SwitchSteps(
                store = ProfileStore(storage),
                resetController = { reset },
                restarter = { events += "restart" },
                logController = mock<LogController>(),
            ),
            scope = backgroundScope,
            dispatcher = StandardTestDispatcher(testScheduler),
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
    fun `a failed reset clears the mark and saves nothing`() = runTest {
        reset.result = CompletableDeferred(ResetWalletPartialState.Failure("documents left"))

        val outcome = switcher().switchTo(dev)

        assertEquals(SwitchOutcome.Failed(Stage.RESET, "IllegalStateException: documents left"), outcome)
        assertEquals(listOf("mark upstream-dev", "reset", "clear mark"), events)
        assertEquals("upstream-demo" to null, storage.stored to storage.pending)
    }

    @Test
    fun `a mark that cannot be saved stops the switch before the reset`() = runTest {
        storage.failingWrite = "mark"

        val outcome = switcher().switchTo(dev)

        assertEquals(Stage.BEFORE_RESET, (outcome as SwitchOutcome.Failed).stage)
        assertEquals(emptyList<String>(), events)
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
    fun `one switch at a time`() = runTest {
        reset.result = CompletableDeferred()
        val switcher = switcher()

        val first = async { switcher.switchTo(dev) }
        runCurrent()
        assertEquals(SwitchOutcome.Refused(Reason.ALREADY_RUNNING), switcher.switchTo(dev))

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
    fun `with no pending switch there is nothing to finish`() = runTest {
        assertEquals(null, switcher().pendingSwitch())
        assertEquals(SwitchOutcome.Refused(Reason.NOTHING_PENDING), switcher().finishPendingSwitch())
        assertEquals(emptyList<String>(), events)
    }
}
