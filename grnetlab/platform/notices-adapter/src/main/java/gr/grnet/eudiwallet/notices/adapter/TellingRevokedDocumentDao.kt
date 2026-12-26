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

import eu.europa.ec.businesslogic.controller.log.LogController
import eu.europa.ec.storagelogic.dao.RevokedDocumentDao
import eu.europa.ec.storagelogic.model.RevocationStatus
import eu.europa.ec.storagelogic.model.RevokedDocument
import gr.grnet.eudiwallet.notices.DocumentBlock
import gr.grnet.eudiwallet.notices.NoticeStep
import gr.grnet.eudiwallet.notices.StatusNotice
import gr.grnet.eudiwallet.notices.noticeStep
import kotlinx.coroutines.CancellationException

/**
 * Upstream's records of blocked documents, which also tell the user what changes in them. Upstream's
 * check of the documents' status (`RevocationWorkManager`) writes each change through [store] and
 * [delete]; [delete] also follows a document that was deleted or replaced. Its other writes are not
 * used in upstream's code, and "Reset wallet" empties the table without them.
 *
 * It tells first and writes after: when the app ends in between, the next check finds the same change
 * and tells it again. The other way round nobody would hear of it. A notice that fails is logged and
 * never stops the write, which keeps the document from being used.
 *
 * [nameOf]: the name of a document of the open wallet, or null when it has none with that id.
 */
class TellingRevokedDocumentDao(
    private val upstream: RevokedDocumentDao,
    private val nameOf: (documentId: String) -> String?,
    private val isResetting: () -> Boolean,
    private val notices: StatusNotices,
    private val logController: LogController,
) : RevokedDocumentDao by upstream {
    override suspend fun store(value: RevokedDocument) {
        tell(value.identifier, after = value.status.block)
        upstream.store(value)
    }

    override suspend fun delete(identifier: String) {
        tell(identifier, after = null)
        upstream.delete(identifier)
    }

    private suspend fun tell(documentId: String, after: DocumentBlock?) {
        if (isResetting()) return
        runCatching { tellOrRemove(documentId, after) }.getOrElse { error ->
            if (error is CancellationException) throw error
            logController.e {
                "grnetlab: a document's new status could not be told: ${error.stackTraceToString()}"
            }
        }
    }

    private suspend fun tellOrRemove(documentId: String, after: DocumentBlock?) {
        val name = nameOf(documentId)
        val before = upstream.retrieve(documentId)?.status?.block
        when (val step = noticeStep(before, after, isInWallet = name != null)) {
            is NoticeStep.Tell -> notices.tell(StatusNotice(documentId, name.orEmpty(), step.news))
            NoticeStep.Remove -> {
                notices.remove(documentId)
                // Deleted during the check, or Wallet Core could not read it: it answers the same for both.
                if (after != null) logController.w { "grnetlab: not told, the document was not found: $after" }
            }
            NoticeStep.Unchanged -> Unit
        }
    }
}

private val RevocationStatus.block: DocumentBlock
    get() = when (this) {
        RevocationStatus.INVALID -> DocumentBlock.REVOKED
        RevocationStatus.SUSPENDED -> DocumentBlock.SUSPENDED
        RevocationStatus.UNRECOGNISED -> DocumentBlock.UNRECOGNISED
    }
