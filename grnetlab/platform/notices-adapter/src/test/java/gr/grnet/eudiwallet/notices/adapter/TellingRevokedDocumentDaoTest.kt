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

package gr.grnet.eudiwallet.notices.adapter

import android.app.Application
import androidx.work.ListenableWorker
import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.corelogic.controller.WalletCoreDocumentsController
import eu.europa.ec.corelogic.worker.RevocationWorkManager
import eu.europa.ec.eudi.statium.Status
import eu.europa.ec.eudi.wallet.document.IssuedDocument
import eu.europa.ec.resourceslogic.provider.ResourceProviderImpl
import eu.europa.ec.storagelogic.dao.StatusRefreshFailureDao
import eu.europa.ec.storagelogic.model.RevocationStatus
import eu.europa.ec.storagelogic.model.RevokedDocument
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TellingRevokedDocumentDaoTest {
    private val events = mutableListOf<String>()
    private val upstream = FakeRevokedDocumentDao(events)
    private val notices = RecordingNotices(events)
    private val logController = mock<LogController>()
    private var name: String? = "PID"
    private var isResetting = false

    private val dao = TellingRevokedDocumentDao(
        upstream = upstream,
        nameOf = { id -> name.takeIf { id == ID } },
        isResetting = { isResetting },
        notices = notices,
        logController = logController,
    )

    private fun given(status: RevocationStatus) {
        upstream.records[ID] = RevokedDocument(ID, status)
    }

    private suspend fun store(status: RevocationStatus) = dao.store(RevokedDocument(ID, status))

    /** The next check finds a change again that was told and not written; one written and not told is lost. */
    @Test
    fun `a change is told, then written`() = runTest {
        store(RevocationStatus.SUSPENDED)
        store(RevocationStatus.INVALID)
        dao.delete(ID)

        assertEquals(
            listOf(
                "told PID: SUSPENDED", "stored SUSPENDED",
                "told PID: REVOKED", "stored INVALID",
                "told PID: WORKS_AGAIN", "deleted",
            ),
            events,
        )
    }

    @Test
    fun `a status the wallet does not know is told as such`() = runTest {
        store(RevocationStatus.UNRECOGNISED)

        assertEquals(listOf("told PID: UNRECOGNISED", "stored UNRECOGNISED"), events)
    }

    @Test
    fun `the notice of a deleted or replaced document goes, also when nothing was recorded`() = runTest {
        name = null

        dao.delete(ID)

        assertEquals(listOf("notice removed", "deleted"), events)
    }

    @Test
    fun `a document that is not found is recorded, not told, and that is logged`() = runTest {
        name = null

        store(RevocationStatus.INVALID)

        assertEquals(listOf("notice removed", "stored INVALID"), events)
        val line = argumentCaptor<() -> String>()
        verify(logController).w(line.capture())
        assertEquals("grnetlab: not told, the document was not found: REVOKED", line.firstValue())
    }

    @Test
    fun `during Reset wallet nothing is told`() = runTest {
        given(RevocationStatus.SUSPENDED)
        isResetting = true

        store(RevocationStatus.INVALID)
        dao.delete(ID)

        assertEquals(listOf("stored INVALID", "deleted"), events)
    }

    /** The record is what keeps the document from being used. */
    @Test
    fun `a notice that fails is logged and the record is still written`() = runTest {
        notices.failure = IllegalStateException("no notices")

        store(RevocationStatus.INVALID)

        assertEquals(listOf("stored INVALID"), events)
        val line = argumentCaptor<() -> String>()
        verify(logController).e(line.capture())
        assertTrue(line.firstValue().contains("no notices"))
    }

    @Test
    fun `a check that Android stops is not taken for a failure`() = runTest {
        notices.failure = CancellationException("stopped")

        val result = runCatching { store(RevocationStatus.INVALID) }

        assertTrue(result.exceptionOrNull() is CancellationException)
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun `a change whose record could not be written is told again by the next check`() = runTest {
        upstream.writeFailure = IllegalStateException("disk full")
        assertTrue(runCatching { store(RevocationStatus.INVALID) }.isFailure)
        upstream.writeFailure = null

        store(RevocationStatus.INVALID)

        assertEquals(listOf("told PID: REVOKED", "told PID: REVOKED", "stored INVALID"), events)
    }

    @Test
    fun `reading is upstream's`() = runTest {
        given(RevocationStatus.SUSPENDED)

        assertEquals(upstream.records[ID], dao.retrieve(ID))
        assertEquals(upstream.records.values.toList(), dao.retrieveAll())
        assertEquals(emptyList<String>(), events)
    }

    /** What our notices rest on: upstream's own worker writes each change, once, through this DAO. */
    @Test
    fun `upstream's check tells each change of an issuer once`() = runTest {
        check(Status.Valid)
        assertEquals(emptyList<String>(), events)

        check(Status.Suspended)
        check(Status.Suspended)
        check(Status.Valid)
        check(Status.Valid)
        check(Status.Invalid)
        check(Status.Invalid)

        assertEquals(
            listOf("told PID: SUSPENDED", "told PID: WORKS_AGAIN", "told PID: REVOKED"),
            events.filter { it.startsWith("told") },
        )
    }

    private suspend fun check(status: Status) {
        val document = mock<IssuedDocument> {
            on { id } doReturn ID
            on { name } doReturn "PID"
        }
        val failures = mock<StatusRefreshFailureDao>()
        whenever(failures.retrieveAll()).thenReturn(emptyList())
        val documents = mock<WalletCoreDocumentsController> { on { getAllIssuedDocuments() } doReturn listOf(document) }
        whenever(documents.resolveDocumentStatus(document)).thenReturn(Result.success(status))
        val application = RuntimeEnvironment.getApplication()

        val result = RevocationWorkManager(
            appContext = application,
            workerParams = mock(),
            revokedDocumentDao = dao,
            statusRefreshFailureDao = failures,
            walletCoreDocumentsController = documents,
            walletCoreDCAPIRegistrationController = mock(),
            logController = logController,
            resourceProvider = ResourceProviderImpl(application),
        ).doWork()

        assertEquals(ListenableWorker.Result.success(), result)
    }

    private companion object {
        const val ID = "document-1"
    }
}
