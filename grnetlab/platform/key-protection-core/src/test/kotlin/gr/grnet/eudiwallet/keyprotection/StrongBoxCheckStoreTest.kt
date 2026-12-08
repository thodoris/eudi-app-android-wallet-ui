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
    private val store = StrongBoxCheckStore(storage, osBuild = "build-2")

    @Test
    fun `a phone without StrongBox never starts a check and writes nothing`() {
        assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = false))
        assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = false, again = true))
        assertEquals(emptyList(), storage.written)
    }

    @Test
    fun `a first start saves its attempt before the check starts`() {
        assertEquals(START, store.beginAttempt(strongBoxDeclared = true))

        assertEquals(listOf(StrongBoxCheckRecord(attemptsStarted = 1, attemptsOsBuild = "build-2")), storage.written)
        assertNull(store.latestResult())
    }

    @Test
    fun `a finished check stores its result for this OS build, and the next start does not check`() {
        store.beginAttempt(strongBoxDeclared = true)
        store.finish(FAILED)

        assertEquals(StrongBoxCheckRecord(result = FAILED, resultOsBuild = "build-2"), storage.record)
        assertEquals(FAILED, store.latestResult())
        assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = true))
    }

    @Test
    fun `after an OS update the check runs again and the earlier result applies meanwhile`() {
        storage.record = StrongBoxCheckRecord(result = FAILED, resultOsBuild = "build-1")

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

        assertEquals(StrongBoxCheckRecord(result = INCONCLUSIVE, resultOsBuild = "build-2"), storage.record)
        assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = true))
    }

    @Test
    fun `giving up after an OS update keeps the earlier FAILED, and this OS build is done`() {
        storage.record = StrongBoxCheckRecord(result = FAILED, resultOsBuild = "build-1")
        repeat(StrongBoxCheckStore.MAX_ATTEMPTS) { store.beginAttempt(strongBoxDeclared = true) }

        assertEquals(GAVE_UP, store.beginAttempt(strongBoxDeclared = true))

        assertEquals(StrongBoxCheckRecord(result = FAILED, resultOsBuild = "build-2"), storage.record)
        assertEquals(NOT_NEEDED, store.beginAttempt(strongBoxDeclared = true))
    }

    @Test
    fun `an inconclusive check keeps an earlier PASSED or FAILED, and is stored when there is none`() {
        listOf(PASSED, FAILED).forEach { earlier ->
            storage.record = StrongBoxCheckRecord(result = earlier, resultOsBuild = "build-1")
            store.beginAttempt(strongBoxDeclared = true)

            assertEquals(earlier, store.finish(INCONCLUSIVE), "earlier $earlier")
            assertEquals(StrongBoxCheckRecord(result = earlier, resultOsBuild = "build-2"), storage.record)
        }
        storage.record = StrongBoxCheckRecord()
        store.beginAttempt(strongBoxDeclared = true)

        assertEquals(INCONCLUSIVE, store.finish(INCONCLUSIVE))
        assertEquals(StrongBoxCheckRecord(result = INCONCLUSIVE, resultOsBuild = "build-2"), storage.record)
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

        assertEquals(StrongBoxCheckRecord(attemptsStarted = 1, attemptsOsBuild = "build-2"), storage.record)
    }

    @Test
    fun `check again runs despite a result and counts from a first attempt, keeping the result meanwhile`() {
        storage.record = StrongBoxCheckRecord(result = INCONCLUSIVE, resultOsBuild = "build-2")

        assertEquals(START, store.beginAttempt(strongBoxDeclared = true, again = true))

        assertEquals(
            StrongBoxCheckRecord(
                result = INCONCLUSIVE,
                resultOsBuild = "build-2",
                attemptsStarted = 1,
                attemptsOsBuild = "build-2",
            ),
            storage.record,
        )
        assertEquals(INCONCLUSIVE, store.latestResult())
    }
}
