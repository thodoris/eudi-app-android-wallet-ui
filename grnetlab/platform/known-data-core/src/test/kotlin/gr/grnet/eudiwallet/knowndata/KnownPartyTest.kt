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

class KnownPartyTest {
    private val vat = RegisteredId(scheme = "VAT", value = "123")
    private val shop = Party(name = "Shop", registeredId = vat, identity = Identity.REGISTERED)

    private fun claim(vararg path: String, document: String = "pid") = SharedClaim(document, path.toList())

    private fun sharing(
        day: Int,
        party: Party = shop,
        purpose: String? = null,
        claims: Set<SharedClaim> = setOf(claim("given_name")),
    ) = Sharing(
        id = "sharing-$day",
        time = LocalDateTime.of(2026, 12, day, 10, 0),
        party = party,
        purpose = purpose,
        claims = claims,
    )

    private fun List<KnownParty>.ids() = map { party -> party.sharings.map { it.id } }

    @Test
    fun `the party with the newest sharing comes first, and its sharings newest first`() {
        val bank = Party(name = "Bank", registeredId = null, identity = Identity.CERTIFICATE)

        val parties = listOf(sharing(1), sharing(2, party = bank), sharing(3)).byParty()

        assertEquals(listOf(listOf("sharing-3", "sharing-1"), listOf("sharing-2")), parties.ids())
        assertEquals(listOf("Shop", "Bank"), parties.map { it.name })
        assertEquals(listOf(Identity.REGISTERED, Identity.CERTIFICATE), parties.map { it.identity })
    }

    @Test
    fun `a sharing without data does not count`() {
        assertEquals(emptyList(), listOf(sharing(1, claims = emptySet())).byParty())
    }

    @Test
    fun `a verified party that changed its name stays one party, under its newest name`() {
        val parties = listOf(sharing(1), sharing(2, party = shop.copy(name = "New shop"))).byParty()

        assertEquals(listOf("New shop"), parties.map { it.name })
    }

    @Test
    fun `verified parties with the same name and other identifiers are two`() {
        val other = shop.copy(registeredId = vat.copy(value = "456"))

        assertEquals(2, listOf(sharing(1), sharing(2, party = other)).byParty().size)
    }

    /** Another party can show the certificate of the real one: its identifier proves nothing then. */
    @Test
    fun `a party that was not verified never joins the one it claims to be`() {
        val parties = listOf(
            sharing(1),
            sharing(2, party = shop.copy(identity = Identity.CERTIFICATE)),
            sharing(3, party = shop.copy(identity = Identity.UNVERIFIED)),
        ).byParty()

        assertEquals(listOf(listOf("sharing-3"), listOf("sharing-2"), listOf("sharing-1")), parties.ids())
    }

    @Test
    fun `a verified party without an identifier goes by its name, apart from others with that name`() {
        val noId = shop.copy(registeredId = null)
        val parties = listOf(
            sharing(1, party = noId),
            sharing(2, party = noId.copy(identity = Identity.CERTIFICATE)),
            sharing(3, party = noId),
        ).byParty()

        assertEquals(listOf(listOf("sharing-3", "sharing-1"), listOf("sharing-2")), parties.ids())
    }

    @Test
    fun `without verification the name decides, not the identifier`() {
        val claimed = shop.copy(identity = Identity.UNVERIFIED)
        val parties = listOf(
            sharing(1, party = claimed),
            sharing(2, party = claimed.copy(registeredId = null)),
            sharing(3, party = claimed.copy(name = "Bank")),
        ).byParty()

        assertEquals(listOf(listOf("sharing-3"), listOf("sharing-2", "sharing-1")), parties.ids())
    }

    @Test
    fun `sharings without a name are one unknown party`() {
        val unknown = Party(name = null, registeredId = null, identity = Identity.UNVERIFIED)

        val parties = listOf(sharing(1, party = unknown), sharing(2, party = unknown)).byParty()

        assertEquals(listOf<String?>(null), parties.map { it.name })
    }

    @Test
    fun `each piece of data has the last time it was received, by document`() {
        val name = claim("given_name")
        val licenceName = claim("given_name", document = "mdl")
        val sex = claim("sex")

        val party = listOf(
            sharing(1, claims = setOf(name, sex)),
            sharing(2, claims = setOf(licenceName)),
            sharing(3, claims = setOf(name)),
        ).byParty().single()

        assertEquals(
            listOf(name to 3, licenceName to 2, sex to 1),
            party.lastReceived.map { (claim, time) -> claim to time.dayOfMonth },
        )
    }

    @Test
    fun `each purpose is listed once, the newest first`() {
        val party = listOf(
            sharing(1, purpose = "Age check"),
            sharing(2, purpose = "Delivery"),
            sharing(3, purpose = "Age check"),
            sharing(4),
        ).byParty().single()

        assertEquals(listOf("Age check", "Delivery"), party.purposes)
    }

    @Test
    fun `data that is one person's alone lets a party recognise them`() {
        listOf(
            setOf(claim("personal_administrative_number")),
            setOf(claim("email")),
            setOf(claim("portrait")),
            setOf(claim("signature_usual_mark")),
            setOf(claim("family_name"), claim("birth_date")),
            setOf(claim("family_name"), claim("birthdate")),
        ).forEach { claims ->
            val party = listOf(sharing(1), sharing(2, claims = claims)).byParty().single()

            assertEquals(Recognition.YES, party.recognition, "$claims")
        }
    }

    @Test
    fun `other data only possibly does, never not at all`() {
        listOf(
            listOf(setOf(claim("age_over_18"))),
            // The document itself, with no other data.
            listOf(setOf(claim())),
            listOf(setOf(claim("family_name"), claim("given_name"))),
            // Received apart, the wallet cannot tell whether the party joined them.
            listOf(setOf(claim("family_name")), setOf(claim("birth_date"))),
        ).forEach { received ->
            val sharings = received.mapIndexed { index, claims -> sharing(index + 1, claims = claims) }

            assertEquals(Recognition.POSSIBLY, sharings.byParty().single().recognition, "$received")
        }
    }
}
