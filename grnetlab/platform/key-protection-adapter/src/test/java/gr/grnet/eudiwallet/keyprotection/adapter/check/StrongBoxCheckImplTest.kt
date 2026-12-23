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

package gr.grnet.eudiwallet.keyprotection.adapter.check

import gr.grnet.eudiwallet.keyprotection.KeyStep
import gr.grnet.eudiwallet.keyprotection.KeyStepFailure
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckRecord
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckResult
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckResult.FAILED
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckResult.INCONCLUSIVE
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckResult.PASSED
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckRun
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckStorage
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StrongBoxCheckImplTest {
    private class FakeStorage : StrongBoxCheckStorage {
        var record = StrongBoxCheckRecord()
        var writesBeforeFailure = Int.MAX_VALUE

        override fun read() = record

        override fun write(record: StrongBoxCheckRecord) {
            check(writesBeforeFailure-- > 0) { "disk full" }
            this.record = record
        }
    }

    private class FakeProbe(
        private val control: KeyStepFailure? = null,
        private val strongBox: KeyStepFailure? = null,
        private val gate: CompletableDeferred<Unit>? = null,
    ) : KeyProbe {
        val asked = mutableListOf<Boolean>()

        override suspend fun probe(strongBox: Boolean): KeyStepFailure? {
            asked += strongBox
            gate?.await()
            return if (strongBox) this.strongBox else control
        }
    }

    private val storage = FakeStorage()
    private val lines = mutableListOf<String>()
    private var probesMade = 0
    private val keystoreError = KeyStepFailure(KeyStep.CREATE, IllegalStateException("Error creating key"))

    /** The record once a check started at [NOW] on this OS build did not pass, with the result that [applies]. */
    private fun notPassed(applies: StrongBoxCheckResult, attempts: Int) = StrongBoxCheckRecord(
        result = applies,
        resultOsBuild = "build-1",
        attemptsStarted = attempts,
        attemptsOsBuild = "build-1",
        lastStartedAt = NOW,
    )

    private fun TestScope.newCheck(probe: KeyProbe = FakeProbe(), declared: Boolean = true) =
        StrongBoxCheckImpl(
            store = StrongBoxCheckStore(storage, osBuild = "build-1", now = { NOW }),
            strongBoxDeclared = declared,
            makeProbe = {
                probesMade++
                probe
            },
            log = { lines += it },
            scope = this,
        )

    @Test
    fun `both keys working store PASSED for this OS build and log it`() = runTest {
        val probe = FakeProbe()
        val check = newCheck(probe)

        check.start()
        advanceUntilIdle()

        assertEquals(listOf(false, true), probe.asked)
        assertEquals(StrongBoxCheckRecord(result = PASSED, resultOsBuild = "build-1"), storage.record)
        assertEquals(PASSED, check.state.latestResult)
        assertEquals(listOf(StrongBoxCheckRun.BothWorked.logLine()), lines)
    }

    @Test
    fun `StrongBox failing after a working control stores FAILED`() = runTest {
        val check = newCheck(FakeProbe(strongBox = keystoreError))

        check.start()
        advanceUntilIdle()

        assertEquals(FAILED, storage.record.result)
        assertEquals(FAILED, check.state.latestResult)
        assertEquals(listOf(StrongBoxCheckRun.StrongBoxFailed(keystoreError).logLine()), lines)
    }

    @Test
    fun `a failing control is inconclusive and StrongBox is not tried`() = runTest {
        val probe = FakeProbe(control = keystoreError)
        val check = newCheck(probe)

        check.start()
        advanceUntilIdle()

        assertEquals(listOf(false), probe.asked)
        assertEquals(INCONCLUSIVE, storage.record.result)
        assertEquals(listOf(StrongBoxCheckRun.ControlFailed(keystoreError).logLine()), lines)
    }

    @Test
    fun `a probe that cannot be made is inconclusive`() = runTest {
        val error = IllegalStateException("Not an application context")
        val check = StrongBoxCheckImpl(
            store = StrongBoxCheckStore(storage, osBuild = "build-1", now = { NOW }),
            strongBoxDeclared = true,
            makeProbe = { throw error },
            log = { lines += it },
            scope = this,
        )

        check.start()
        advanceUntilIdle()

        assertEquals(INCONCLUSIVE, storage.record.result)
        assertEquals(listOf(StrongBoxCheckRun.NotStarted(error).logLine()), lines)
    }

    @Test
    fun `a phone without StrongBox makes no probe and stores nothing`() = runTest {
        val check = newCheck(declared = false)

        check.start()
        advanceUntilIdle()

        assertEquals(0, probesMade)
        assertEquals(StrongBoxCheckRecord(), storage.record)
        assertNull(check.state.latestResult)
        assertEquals(false, check.state.strongBoxDeclared)
        assertEquals(emptyList<String>(), lines)
    }

    @Test
    fun `a pass on this OS build means no check`() = runTest {
        storage.record = StrongBoxCheckRecord(result = PASSED, resultOsBuild = "build-1")
        val check = newCheck()

        check.start()
        advanceUntilIdle()

        assertEquals(0, probesMade)
        assertEquals(PASSED, check.state.latestResult)
        assertEquals(emptyList<String>(), lines)
    }

    @Test
    fun `a failure of an earlier start is checked again, applies meanwhile, and a pass replaces it`() = runTest {
        storage.record = notPassed(FAILED, attempts = 1).copy(lastStartedAt = 0)
        val gate = CompletableDeferred<Unit>()
        val check = newCheck(FakeProbe(gate = gate))

        check.start()
        runCurrent()
        assertEquals(1, probesMade)
        assertEquals(FAILED, check.state.latestResult)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(PASSED, check.state.latestResult)
        assertEquals(StrongBoxCheckRecord(result = PASSED, resultOsBuild = "build-1"), storage.record)
    }

    @Test
    fun `while the check runs there is no result, and a second start returns its job without a new attempt`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            val check = newCheck(FakeProbe(gate = gate))

            val first = check.start()
            runCurrent()
            val second = check.start()

            assertSame(first, second)
            assertNull(check.state.latestResult)
            assertEquals(1, storage.record.attemptsStarted)
            assertEquals(1, probesMade)
            gate.complete(Unit)
            advanceUntilIdle()
            assertEquals(PASSED, check.state.latestResult)
        }

    @Test
    fun `giving up after three unfinished attempts logs why and makes no probe`() = runTest {
        storage.record = StrongBoxCheckRecord(attemptsStarted = 3, attemptsOsBuild = "build-1")
        val check = newCheck()

        check.start()
        advanceUntilIdle()

        assertEquals(0, probesMade)
        assertEquals(INCONCLUSIVE, check.state.latestResult)
        assertEquals(listOf(StrongBoxCheckRun.gaveUpLine(INCONCLUSIVE)), lines)
    }

    @Test
    fun `giving up after an OS update keeps the earlier FAILED and says so`() = runTest {
        storage.record = StrongBoxCheckRecord(
            result = FAILED,
            resultOsBuild = "build-0",
            attemptsStarted = 3,
            attemptsOsBuild = "build-1",
        )
        val check = newCheck()

        check.start()
        advanceUntilIdle()

        assertEquals(0, probesMade)
        assertEquals(notPassed(FAILED, attempts = 3).copy(lastStartedAt = null), storage.record)
        assertEquals(FAILED, check.state.latestResult)
        assertEquals(listOf(StrongBoxCheckRun.gaveUpLine(FAILED)), lines)
    }

    @Test
    fun `an inconclusive check after an OS update keeps the earlier FAILED, stored and in this process`() =
        runTest {
            storage.record = StrongBoxCheckRecord(result = FAILED, resultOsBuild = "build-0")
            val check = newCheck(FakeProbe(control = keystoreError))

            check.start()
            advanceUntilIdle()

            assertEquals(notPassed(FAILED, attempts = 1), storage.record)
            assertEquals(FAILED, check.state.latestResult)
            assertEquals(
                listOf(StrongBoxCheckRun.ControlFailed(keystoreError).logLine(), StrongBoxCheckRun.keptLine(FAILED)),
                lines,
            )
        }

    @Test
    fun `a result that cannot be saved still applies in this process`() = runTest {
        storage.writesBeforeFailure = 1
        val check = newCheck(FakeProbe(strongBox = keystoreError))

        check.start()
        advanceUntilIdle()

        assertNull(storage.record.result)
        assertEquals(FAILED, check.state.latestResult)
        assertEquals(2, lines.size)
        val notSaved = "grnetlab: StrongBox check result not saved; it applies in this process only: "
        assertTrue(lines[1], lines[1].startsWith(notSaved))
    }

    @Test
    fun `an inconclusive check whose result cannot be saved keeps the earlier FAILED in this process`() = runTest {
        storage.record = StrongBoxCheckRecord(result = FAILED, resultOsBuild = "build-0")
        storage.writesBeforeFailure = 1
        val check = newCheck(FakeProbe(control = keystoreError))

        check.start()
        advanceUntilIdle()
        // Only the process still holds the kept result once the record is gone.
        storage.record = StrongBoxCheckRecord()

        assertEquals(FAILED, check.state.latestResult)
        assertEquals(3, lines.size)
        assertEquals(StrongBoxCheckRun.ControlFailed(keystoreError).logLine(), lines[0])
        assertTrue(lines[1], lines[1].startsWith("grnetlab: StrongBox check result not saved; "))
        assertEquals(StrongBoxCheckRun.keptLine(FAILED), lines[2])
    }

    @Test
    fun `an attempt that cannot be saved starts no check`() = runTest {
        storage.writesBeforeFailure = 0
        val check = newCheck()

        check.start()
        advanceUntilIdle()

        assertEquals(0, probesMade)
        assertEquals(
            listOf(
                "grnetlab: StrongBox check not started: its attempt was not saved: IllegalStateException: disk full",
            ),
            lines,
        )
    }

    @Test
    fun `check again runs despite a stored result`() = runTest {
        storage.record = StrongBoxCheckRecord(result = FAILED, resultOsBuild = "build-1")
        val check = newCheck()

        check.start(again = true)
        advanceUntilIdle()

        assertEquals(1, probesMade)
        assertEquals(PASSED, check.state.latestResult)
    }

    private companion object {
        /** Later than the first retry's wait after a check at 0. */
        const val NOW = 2 * StrongBoxCheckStore.HOUR_MILLIS
    }
}
