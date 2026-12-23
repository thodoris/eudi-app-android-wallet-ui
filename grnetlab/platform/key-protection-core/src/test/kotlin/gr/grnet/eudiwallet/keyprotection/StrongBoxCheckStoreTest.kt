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

package gr.grnet.eudiwallet.keyprotection

import gr.grnet.eudiwallet.keyprotection.AttemptDecision.GAVE_UP
import gr.grnet.eudiwallet.keyprotection.AttemptDecision.NOT_NEEDED
import gr.grnet.eudiwallet.keyprotection.AttemptDecision.START
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckResult.FAILED
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckResult.INCONCLUSIVE
import gr.grnet.eudiwallet.keyprotection.StrongBoxCheckResult.PASSED
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StrongBoxCheckStoreTest {
    private class FakeStorage(var record: StrongBoxCheckRecord = StrongBoxCheckRecord()) : StrongBoxCheckStorage {
        val written = mutableListOf<StrongBoxCheckRecord>()

        override fun read(): StrongBoxCheckRecord = record

        override fun write(record: StrongBoxCheckRecord) {
            written += record
            this.record = record
        }
    }

    private val storage = FakeStorage()
    private var time = 1_000L
    private val store = StrongBoxCheckStore(storage, osBuild = "build-2", now = { time })

    /** The record once a check started now on this OS build did not pass, with the result that [applies]. */
    private fun notPassed(applies: StrongBoxCheckResult, attempts: Int) = StrongBoxCheckRecord(
        result = applies,
        resultOsBuild = "build-2",
        attemptsStarted = attempts,
        attemptsOsBuild = "build-2",
        lastStartedAt = time,
    )

    /** The record once a first check has started now on this OS build. */
    private fun firstAttempt() =
        StrongBoxCheckRecord(attemptsStarted = 1, attemptsOsBuild = "build-2", lastStartedAt = time)

    @Test
    fun `a phone without StrongBox never starts a check and writes nothing`() {
        assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = false))
        assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = false, again = true))
        assertEquals(emptyList(), storage.written)
    }

    @Test
    fun `a first start saves its attempt before the check starts`() {
        assertEquals(START, store.beginAttempt(strongBoxDeclared = true))

        assertEquals(listOf(firstAttempt()), storage.written)
        assertNull(store.latestResult())
    }

    @Test
    fun `a check that passed is the last one on its OS build`() {
        store.beginAttempt(strongBoxDeclared = true)
        store.finish(PASSED)

        assertEquals(StrongBoxCheckRecord(result = PASSED, resultOsBuild = "build-2"), storage.record)
        time += StrongBoxCheckStore.DAY_MILLIS
        assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = true))
    }

    @Test
    fun `a check that did not pass applies and runs again after an hour, then after a day, then no more`() {
        listOf(FAILED, INCONCLUSIVE).forEach { outcome ->
            storage.record = StrongBoxCheckRecord()
            listOf(StrongBoxCheckStore.HOUR_MILLIS, StrongBoxCheckStore.DAY_MILLIS).forEach { wait ->
                assertEquals(START, store.beginAttempt(strongBoxDeclared = true), "$outcome, before a wait of $wait")
                assertEquals(outcome, store.finish(outcome))
                assertEquals(outcome, store.latestResult())

                time += wait - 1
                assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = true), "$outcome, too soon")
                time += 1
            }
            assertEquals(START, store.beginAttempt(strongBoxDeclared = true), "$outcome, the third check")
            store.finish(outcome)

            time += StrongBoxCheckStore.DAY_MILLIS
            assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = true), "$outcome, after the third check")
        }
    }

    /** A profile switch or a swipe ends the process sooner than a failing StrongBox answers. */
    @Test
    fun `a retry that never finishes counts, and the next one waits as after one that did`() {
        store.beginAttempt(strongBoxDeclared = true)
        store.finish(FAILED)
        time += StrongBoxCheckStore.HOUR_MILLIS
        assertEquals(START, store.beginAttempt(strongBoxDeclared = true))

        assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = true))
        time += StrongBoxCheckStore.DAY_MILLIS
        assertEquals(START, store.beginAttempt(strongBoxDeclared = true))

        time += StrongBoxCheckStore.DAY_MILLIS
        assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = true))
        assertEquals(FAILED, store.latestResult())
    }

    @Test
    fun `a pass whose Check again never finished is checked once more`() {
        store.beginAttempt(strongBoxDeclared = true)
        store.finish(PASSED)
        assertEquals(START, store.beginAttempt(strongBoxDeclared = true, again = true))

        time += StrongBoxCheckStore.HOUR_MILLIS
        assertEquals(START, store.beginAttempt(strongBoxDeclared = true))
        assertEquals(PASSED, store.latestResult())
    }

    @Test
    fun `a retry that passes replaces the failure, and no check follows`() {
        store.beginAttempt(strongBoxDeclared = true)
        store.finish(FAILED)
        time += StrongBoxCheckStore.DAY_MILLIS

        assertEquals(START, store.beginAttempt(strongBoxDeclared = true))
        assertEquals(FAILED, store.latestResult())
        assertEquals(PASSED, store.finish(PASSED))

        assertEquals(StrongBoxCheckRecord(result = PASSED, resultOsBuild = "build-2"), storage.record)
    }

    /** A record of the app before retries: the result alone. */
    @Test
    fun `a failure stored without its time and attempts is checked again, a pass is not`() {
        storage.record = StrongBoxCheckRecord(result = PASSED, resultOsBuild = "build-2")
        assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = true))

        storage.record = StrongBoxCheckRecord(result = FAILED, resultOsBuild = "build-2")
        assertEquals(START, store.beginAttempt(strongBoxDeclared = true))
    }

    @Test
    fun `a clock set back does not hold the retry up`() {
        store.beginAttempt(strongBoxDeclared = true)
        store.finish(FAILED)
        time -= 1

        assertEquals(START, store.beginAttempt(strongBoxDeclared = true))
    }

    @Test
    fun `after an OS update the check runs again at once and the earlier result applies meanwhile`() {
        storage.record = notPassed(FAILED, attempts = 1).copy(resultOsBuild = "build-1", attemptsOsBuild = "build-1")

        assertEquals(START, store.beginAttempt(strongBoxDeclared = true))

        assertEquals(FAILED, store.latestResult())
        store.finish(PASSED)
        assertEquals(StrongBoxCheckRecord(result = PASSED, resultOsBuild = "build-2"), storage.record)
    }

    @Test
    fun `three attempts without a result make the fourth start inconclusive, and no check starts after it`() {
        repeat(StrongBoxCheckStore.MAX_ATTEMPTS) {
            assertEquals(START, store.beginAttempt(strongBoxDeclared = true), "attempt ${it + 1}")
        }

        assertEquals(GAVE_UP, store.beginAttempt(strongBoxDeclared = true))

        assertEquals(notPassed(INCONCLUSIVE, attempts = StrongBoxCheckStore.MAX_ATTEMPTS), storage.record)
        time += StrongBoxCheckStore.DAY_MILLIS
        assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = true))
    }

    @Test
    fun `giving up after an OS update keeps the earlier FAILED, and this OS build is done`() {
        storage.record = StrongBoxCheckRecord(result = FAILED, resultOsBuild = "build-1")
        repeat(StrongBoxCheckStore.MAX_ATTEMPTS) { store.beginAttempt(strongBoxDeclared = true) }

        assertEquals(GAVE_UP, store.beginAttempt(strongBoxDeclared = true))

        assertEquals(notPassed(FAILED, attempts = StrongBoxCheckStore.MAX_ATTEMPTS), storage.record)
        time += StrongBoxCheckStore.DAY_MILLIS
        assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = true))
    }

    @Test
    fun `an inconclusive check keeps an earlier PASSED or FAILED until its retry, and is stored when there is none`() {
        listOf(PASSED, FAILED).forEach { earlier ->
            storage.record = StrongBoxCheckRecord(result = earlier, resultOsBuild = "build-1")
            store.beginAttempt(strongBoxDeclared = true)

            assertEquals(earlier, store.finish(INCONCLUSIVE), "earlier $earlier")
            assertEquals(notPassed(earlier, attempts = 1), storage.record)
            time += StrongBoxCheckStore.DAY_MILLIS
            assertEquals(START, store.beginAttempt(strongBoxDeclared = true), "earlier $earlier")
        }
        storage.record = StrongBoxCheckRecord()
        store.beginAttempt(strongBoxDeclared = true)

        assertEquals(INCONCLUSIVE, store.finish(INCONCLUSIVE))
        assertEquals(notPassed(INCONCLUSIVE, attempts = 1), storage.record)
    }

    @Test
    fun `only an inconclusive outcome keeps the earlier result`() {
        (StrongBoxCheckResult.entries + null).forEach { previous ->
            assertEquals(PASSED, StrongBoxCheckStore.resultAfter(previous, PASSED), "previous $previous")
            assertEquals(FAILED, StrongBoxCheckStore.resultAfter(previous, FAILED), "previous $previous")
            assertEquals(previous ?: INCONCLUSIVE, StrongBoxCheckStore.resultAfter(previous, INCONCLUSIVE))
        }
    }

    @Test
    fun `attempts started on an earlier OS build do not count`() {
        storage.record = StrongBoxCheckRecord(attemptsStarted = 3, attemptsOsBuild = "build-1")

        assertEquals(START, store.beginAttempt(strongBoxDeclared = true))

        assertEquals(firstAttempt(), storage.record)
    }

    @Test
    fun `check again runs despite a result and counts from a first attempt, keeping the result meanwhile`() {
        storage.record = notPassed(INCONCLUSIVE, attempts = StrongBoxCheckStore.MAX_ATTEMPTS)

        assertEquals(START, store.beginAttempt(strongBoxDeclared = true, again = true))

        assertEquals(notPassed(INCONCLUSIVE, attempts = 1), storage.record)
        assertEquals(INCONCLUSIVE, store.latestResult())
    }
}
