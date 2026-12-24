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

package gr.grnet.eudiwallet.knowndata

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DataRequestTest {
    private val time = LocalDateTime.of(2026, 12, 24, 10, 0)
    private val shop = Party(name = "Shop", registeredId = null, identity = Identity.CERTIFICATE)

    /** A claim as "document: name.name"; without names, the document itself. */
    private fun claims(vararg claims: String): Set<SharedClaim> = claims.map { claim ->
        val (document, path) = claim.split(": ")
        SharedClaim(document, path.split('.').filter { it.isNotEmpty() })
    }.toSet()

    private fun request(
        offered: Set<SharedClaim> = claims("pid: given_name"),
        sent: Set<SharedClaim> = claims("pid: given_name"),
        isCompleted: Boolean = true,
    ) = DataRequest(
        id = "one",
        time = time,
        party = shop,
        purpose = "Age check",
        offered = offered,
        sent = sent,
        isCompleted = isCompleted,
        asksApproval = false,
    )

    @Test
    fun `the outcome says no more than the history shows`() {
        assertEquals(Outcome.SENT, request().outcome)
        assertEquals(Outcome.POSSIBLY_RECEIVED, request(isCompleted = false).outcome)
        assertEquals(Outcome.NOTHING_SENT, request(sent = emptySet(), isCompleted = false).outcome)
        assertEquals(Outcome.NOT_RECORDED, request(sent = emptySet()).outcome)
    }

    @Test
    fun `data offered and left out of the answer was not sent`() {
        val request = request(offered = claims("pid: given_name", "pid: sex", "pid: address.country"))

        assertEquals(claims("pid: sex", "pid: address.country"), request.notSent)
    }

    @Test
    fun `when nothing was sent, all that was offered was not`() {
        val offered = claims("pid: given_name", "licence: ")

        assertEquals(offered, request(offered = offered, sent = emptySet()).notSent)
    }

    /** An SD-JWT VC is asked for a whole address, and its answer names each part. */
    @Test
    fun `a part or the whole of the data offered counts as sent`() {
        val parts = request(offered = claims("pid: address"), sent = claims("pid: address.locality"))
        val whole = request(offered = claims("pid: address.locality"), sent = claims("pid: address"))
        val otherPart = request(offered = claims("pid: address.country"), sent = claims("pid: address.locality"))

        assertEquals(emptySet(), parts.notSent)
        assertEquals(emptySet(), whole.notSent)
        assertEquals(claims("pid: address.country"), otherPart.notSent)
    }

    /** wallet-core records the first type a request names, not that of the document chosen. */
    @Test
    fun `data sent from a document of another type counts as sent`() {
        val request = request(offered = claims("pid 1: given_name", "pid 1: sex"), sent = claims("pid 2: given_name"))

        assertEquals(claims("pid 1: sex"), request.notSent)
    }

    @Test
    fun `a document itself is sent with any of its data, and does not count as its data`() {
        assertEquals(emptySet(), request(offered = claims("pid: ")).notSent)
        assertEquals(claims("pid: sex"), request(offered = claims("pid: sex"), sent = claims("pid: ")).notSent)
    }

    @Test
    fun `a request that sent data is a sharing, whatever its result`() {
        val sharing = Sharing(
            id = "one",
            time = time,
            party = shop,
            purpose = "Age check",
            claims = claims("pid: given_name"),
        )

        assertEquals(sharing, request().sharing)
        assertEquals(sharing, request(isCompleted = false).sharing)
        assertNull(request(sent = emptySet()).sharing)
    }

    @Test
    fun `a sharing with one person's data lets the party recognise them`() {
        assertEquals(Recognition.YES, request(sent = claims("pid: portrait")).sharing?.recognition)
        assertEquals(Recognition.POSSIBLY, request().sharing?.recognition)
    }
}
