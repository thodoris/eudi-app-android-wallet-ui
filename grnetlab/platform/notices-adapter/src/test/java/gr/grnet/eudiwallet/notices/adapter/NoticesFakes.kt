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

import eu.europa.ec.storagelogic.dao.RevokedDocumentDao
import eu.europa.ec.storagelogic.model.RevokedDocument
import gr.grnet.eudiwallet.notices.StatusNotice

/** Upstream's table in memory; each write is noted in [events]. */
internal class FakeRevokedDocumentDao(private val events: MutableList<String>) : RevokedDocumentDao {
    val records = mutableMapOf<String, RevokedDocument>()
    var writeFailure: Exception? = null

    override suspend fun store(value: RevokedDocument) {
        writeFailure?.let { throw it }
        events += "stored ${value.status}"
        records[value.identifier] = value
    }

    override suspend fun storeAll(values: List<RevokedDocument>) = values.forEach { store(it) }

    override suspend fun retrieve(identifier: String): RevokedDocument? = records[identifier]

    override suspend fun retrieveAll(): List<RevokedDocument> = records.values.toList()

    override suspend fun update(value: RevokedDocument) = store(value)

    override suspend fun delete(identifier: String) {
        events += "deleted"
        records -= identifier
    }

    override suspend fun deleteAll() = records.clear()
}

/** Notes what is told and removed in [events]. */
internal class RecordingNotices(private val events: MutableList<String>) : StatusNotices {
    var failure: Throwable? = null

    override fun tell(notice: StatusNotice) {
        failure?.let { throw it }
        events += "told ${notice.documentName}: ${notice.news}"
    }

    override fun remove(documentId: String) {
        events += "notice removed"
    }

    override fun removeAll() {
        events += "all notices removed"
    }
}
