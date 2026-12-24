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

package gr.grnet.eudiwallet.knowndata.adapter

import gr.grnet.eudiwallet.knowndata.Sharing

/** Every time the open wallet shared data. */
interface SharingHistory {
    suspend fun read(): List<Sharing>
}

/**
 * The [requests] that sent data. A presentation that failed may have shared data all the same
 * (upstream's note on `canRequestDataDeletion`), so what was sent counts, not the result.
 */
class SharingHistoryImpl(
    private val requests: RequestHistory,
) : SharingHistory {
    override suspend fun read(): List<Sharing> = requests.read().mapNotNull { it.sharing }
}
